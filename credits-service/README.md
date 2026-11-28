# credits-service

Orquesta la solicitud de credito: valida cliente y oficina, obtiene la evaluacion de riesgo, resuelve la regla de aprobacion y controla el desembolso.

- Puerto: `8086`
- Base local/Compose: `credit_credits` en `5437`
- Base de pruebas: `credit_credits_test`
- Dependencias: `clients-service`, `offices-service`, `policies-service`, `risks-service`

## Variables

| Variable                                  | Obligatoria          | Default                                           |
| ----------------------------------------- | -------------------- | ------------------------------------------------- |
| `JWT_SECRET`                              | si, >= 32 bytes      | -                                                 |
| `JWT_ISSUER`                              | no                   | `auth-service`                                    |
| `CREDITS_DB_URL`                          | no                   | `jdbc:postgresql://localhost:5437/credit_credits` |
| `CREDITS_DB_USER` / `CREDITS_DB_PASSWORD` | no                   | `credits_user` / `credits_pass`                   |
| `CLIENTS_SERVICE_URL`                     | no                   | `http://localhost:8082`                           |
| `OFFICES_SERVICE_URL`                     | no                   | `http://localhost:8087`                           |
| `POLICIES_SERVICE_URL`                    | no                   | `http://localhost:8084`                           |
| `RISKS_SERVICE_URL`                       | no                   | `http://localhost:8085`                           |
| `INTERNAL_SERVICE_TOKEN`                  | si, >= 32 caracteres | -                                                 |
| `CREDITS_DATA_ENCRYPTION_KEY`             | al guardar cuentas   | 64 caracteres hexadecimales                       |
| `CREDITS_DOCUMENTS_PATH`                  | no                   | `/var/lib/credit-documents`                       |

`CREDITS_DATA_ENCRYPTION_KEY` protege números de cuenta con AES-GCM. Debe inyectarse desde
un gestor de secretos; no se debe guardar en el repositorio. Conserve y respalde la clave:
los números completos no se devuelven por API y la pérdida de la clave impide recuperarlos.
Solo el último bloque de cuatro dígitos se expone enmascarado. El dato de cuenta es opcional;
si se captura sin configurar la clave, el desembolso falla explícitamente.

## Flujo y estados

1. Se consultan cliente y oficina. Si ambos existen, se guarda la solicitud como `PENDING_RISK`.
2. Se consultan la evaluacion de riesgo y la regla de aprobacion. La regla resuelve el metodo de amortizacion y la tasa anual segun el riesgo del cliente.
3. Se guarda el resultado, se calcula una previsualizacion del cronograma y pasa a `UNDER_RISK_REVIEW` o `REJECTED`.
4. Si una dependencia falla despues de guardar, la solicitud queda `PENDING_RISK` y se puede reintentar. Un fallo al consultar cliente u oficina antes de persistir no crea la solicitud.
5. La aprobacion exige el rol de la regla y, si aplica, la misma oficina. El cronograma se recalcula con la fecha de aprobacion y queda congelado.
6. `GERENTE_RIESGO` puede anular la regla con `reason`; se guarda la auditoria.

Metodos soportados: `FRENCH` (cuota constante), `GERMAN` (capital constante) y `AMERICAN`
(interes periodico y capital al vencimiento). El metodo puede enviarse en `POST /api/credits`
como `amortizationMethod`; si se omite, se usa el default de la politica. La tasa **no** se
acepta desde la solicitud.

La resolucion de la regla en `policies-service` envia `X-Internal-Service-Token` con el valor de
`INTERNAL_SERVICE_TOKEN` y no propaga el bearer del usuario.

## API

- `GET /api/credits`: autenticado.
- `GET /api/credits/{id}`: autenticado; incluye condiciones financieras y cronograma.
- `POST /api/credits`: `ASESOR_COMERCIAL`; acepta `amortizationMethod` opcional.
- `POST /api/credits/{id}/retry-risk`: creador, riesgos o gerencia.
- `POST /api/credits/{id}/approve`: rol exigido; body opcional `{"reason":"..."}`.
- `POST /api/credits/{id}/reject`: riesgos, credito o sucursal.
- `POST /api/credits/{id}/disburse`: `CAJERO`, credito o sucursal.
- `GET /api/credits/{id}/documents`: lista los soportes asociados; requiere autenticacion.
- `POST /api/credits/{id}/documents?type=INCOME_PROOF` (o `CO_DEBTOR_INCOME_PROOF`):
  carga multipart autenticada con el campo `file`.
- `GET /api/credits/{id}/documents/{documentId}`: descarga autenticada; el documento debe
  pertenecer a la solicitud indicada.

Los soportes admiten PDF, JPG, JPEG y PNG hasta 5 MiB. El servicio verifica extension y firma
binaria, ignora el MIME declarado por el cliente, usa UUID para el nombre interno y almacena
los bytes fuera de la raiz web en el volumen privado `credits_documents_data`. El volumen
debe persistir en despliegues; no se debe servir su contenido directamente desde un proxy.

El endpoint de desembolso acepta opcionalmente `bankName`, `accountType` (`SAVINGS`,
`CHECKING` o `OTHER`), `accountNumber`, `transactionReference` y `netAmount`. El actor y la
fecha se derivan del JWT y del servidor. La respuesta incluye metadatos capturados y cuenta
enmascarada; nunca el número completo cifrado.

El frontend genera comprobantes distintos solo para `APPROVED` y `DISBURSED`, con datos de
la entidad obtenidos de `offices-service`, cliente, términos, cronograma y auditoría disponible.
Ambos incluyen la leyenda visible “Documento de demostración — sin validez bancaria”; los
datos ausentes aparecen como “No registrado”.

Si `create` no logra evaluar, responde `502` con el id y la ruta de reintento. La evaluacion remota es idempotente.

## Ejecucion local

```bash
export JWT_SECRET="$(openssl rand -base64 48)"
export INTERNAL_SERVICE_TOKEN="$(openssl rand -hex 32)"
mvn -f credits-service/pom.xml spring-boot:run
```

## Pruebas

```bash
mvn -B -ntp -f credits-service/pom.xml test
```

Las pruebas de persistencia ejecutan Liquibase con `drop-first` únicamente en
`credit_credits_test`. No se deben cambiar los parámetros para apuntar a una base que no sea
de pruebas.

## Despliegue individual con Docker

```bash
docker network inspect credit-platform >/dev/null 2>&1 || docker network create credit-platform

docker run -d --name credits-db --network credit-platform \
  -e POSTGRES_DB=credit_credits -e POSTGRES_USER=credits_user -e POSTGRES_PASSWORD=credits_pass \
  -v credits_data:/var/lib/postgresql postgres:18

docker build -f credits-service/Dockerfile -t credits-service .

docker run -d --name credits-service --network credit-platform -p 8086:8086 \
  -v credits_documents_data:/var/lib/credit-documents \
  -e CREDITS_DB_URL=jdbc:postgresql://credits-db:5432/credit_credits \
  -e CREDITS_DB_USER=credits_user -e CREDITS_DB_PASSWORD=credits_pass \
  -e CLIENTS_SERVICE_URL=http://clients-service:8082 \
  -e OFFICES_SERVICE_URL=http://offices-service:8087 \
  -e POLICIES_SERVICE_URL=http://policies-service:8084 \
  -e RISKS_SERVICE_URL=http://risks-service:8085 \
  -e JWT_SECRET="$JWT_SECRET" -e JWT_ISSUER=auth-service \
  -e INTERNAL_SERVICE_TOKEN="$INTERNAL_SERVICE_TOKEN" \
  -e CREDITS_DATA_ENCRYPTION_KEY="$CREDITS_DATA_ENCRYPTION_KEY" \
  credits-service

curl -fsS http://localhost:8086/actuator/health
```

Todas las dependencias deben estar en la misma red y compartir `JWT_SECRET` e `JWT_ISSUER`.

## Documentacion e integracion

- [Arquitectura del sistema](../docs/architecture.md)
- [Arquitectura backend](../docs/backend-architecture.md)
- [Roadmap](../docs/roadmap.md)

El servicio acepta y devuelve `X-Correlation-Id`. Los errores usan `{"error":"..."}`; las
validaciones incluyen `fields`. Un fallo remoto posterior al guardado responde `502` o `409`
e incluye el ID para reintento. Healthcheck: `/actuator/health`. El Dockerfile se construye
desde la raiz con `docker build -f credits-service/Dockerfile .`.
