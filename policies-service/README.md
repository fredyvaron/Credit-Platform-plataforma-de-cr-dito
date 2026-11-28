# policies-service

Administra la politica de riesgo activa, sus umbrales y las reglas de aprobacion por monto, oficina, riesgo de oficina y riesgo de cliente.

- Puerto: `8084`
- Base local/Compose: `credit_policies` en `5435`
- Base de pruebas: `credit_policies_test`
- Dependencias externas: ninguna

## Variables

| Variable                                    | Obligatoria     | Default                                            |
| ------------------------------------------- | --------------- | -------------------------------------------------- |
| `JWT_SECRET`                                | si, >= 32 bytes | -                                                  |
| `JWT_ISSUER`                                | no              | `auth-service`                                     |
| `POLICIES_DB_URL`                           | no              | `jdbc:postgresql://localhost:5435/credit_policies` |
| `POLICIES_DB_USER` / `POLICIES_DB_PASSWORD` | no              | `policies_user` / `policies_pass`                  |
| `INTERNAL_SERVICE_TOKEN`                    | si, >= 32 caracteres | -                                            |

## Politica vigente y reglas

`PUT /api/policies/current` crea la politica vigente si no existe y, en caso contrario, la edita
en sitio. Acepta:

```json
{
  "policyName": "Politica 2026",
  "minScore": 60,
  "maxAmountAutoApprove": 5000,
  "lowRiskMinScore": 80,
  "mediumRiskMinScore": 60,
  "defaultAmortizationMethod": "FRENCH",
  "lowRiskAnnualRate": 12,
  "mediumRiskAnnualRate": 18,
  "highRiskAnnualRate": 24,
  "approvalRules": [
    {
      "minAmount": 0,
      "maxAmount": null,
      "officeCode": null,
      "officeRiskLevel": null,
      "clientRiskLevel": null,
      "requiredRole": "GERENTE_RIESGO",
      "officeScoped": false,
      "priority": 0,
      "active": true
    },
    {
      "minAmount": 0,
      "maxAmount": 5000,
      "officeCode": "CENTRAL",
      "officeRiskLevel": "MEDIUM",
      "clientRiskLevel": "MEDIUM",
      "requiredRole": "GERENTE_SUCURSAL",
      "officeScoped": true,
      "priority": 10,
      "active": true
    }
  ],
  "changeReason": "Ajuste anual de umbrales"
}
```

Una politica activa requiere al menos una regla general: monto minimo `0`, sin maximo,
oficina, riesgo de oficina ni riesgo de cliente. Esa regla evita que una solicitud quede
sin candidato. Las reglas mas especificas se resuelven por prioridad.

Solo puede existir una politica vigente. No hay versiones, borradores ni transiciones de
aprobacion: `PUT /api/policies/current` guarda el cambio directamente, incrementa `revision` y
registra un evento inmutable en el historial. `GET /api/policies/current` devuelve la politica
vigente o `404` si no existe; `GET /api/policies/current/audit` devuelve su historial.

Las tasas son anuales y porcentuales (`12` equivale a `12%`). Si no se envian, se aplican
`FRENCH`, `12`, `18` y `24`. La respuesta de `POST /api/policies/approval-rule` incluye
`amortizationMethod` y `annualInterestRate` resueltos para el nivel de riesgo del cliente:
`LOW`, `MEDIUM` o `HIGH`. El cliente de credito no puede imponer la tasa.

`POST /api/policies/approval-rule` resuelve la regla para un monto y contexto. Devuelve la de mayor prioridad; si no hay coincidencia responde `409`.

Solo `GERENTE_RIESGO` puede crear o editar la politica vigente; `ANALISTA_RIESGOS` y `AUDITOR`
pueden consultarla. El cambio se aplica de inmediato a evaluaciones nuevas; los creditos
existentes conservan el snapshot de las condiciones que recibieron.

`GET /api/policies/active` y `POST /api/policies/approval-rule` son de uso interno entre
servicios. Exigen el header `X-Internal-Service-Token` con el valor de
`INTERNAL_SERVICE_TOKEN`; el gateway elimina ese header enviado por clientes externos.

## Ejecucion local

```bash
export JWT_SECRET="$(openssl rand -base64 48)"
export INTERNAL_SERVICE_TOKEN="$(openssl rand -hex 32)"
mvn -f policies-service/pom.xml spring-boot:run
```

## Pruebas

```bash
mvn -B -ntp -f policies-service/pom.xml test
```

## Despliegue individual con Docker

```bash
docker network inspect credit-platform >/dev/null 2>&1 || docker network create credit-platform

docker run -d --name policies-db --network credit-platform \
  -e POSTGRES_DB=credit_policies -e POSTGRES_USER=policies_user -e POSTGRES_PASSWORD=policies_pass \
  -v policies_data:/var/lib/postgresql postgres:18

docker build -f policies-service/Dockerfile -t policies-service .

docker run -d --name policies-service --network credit-platform -p 8084:8084 \
  -e POLICIES_DB_URL=jdbc:postgresql://policies-db:5432/credit_policies \
  -e POLICIES_DB_USER=policies_user -e POLICIES_DB_PASSWORD=policies_pass \
  -e JWT_SECRET="$JWT_SECRET" -e JWT_ISSUER=auth-service \
  -e INTERNAL_SERVICE_TOKEN="$INTERNAL_SERVICE_TOKEN" \
  policies-service

curl -fsS http://localhost:8084/actuator/health
```

Debe existir al menos una politica activa para evaluar solicitudes. Las reglas aplicadas a
creditos existentes no se modifican retroactivamente porque cada solicitud conserva su snapshot.

## Documentacion e integracion

- [Arquitectura del sistema](../docs/architecture.md)
- [Arquitectura backend](../docs/backend-architecture.md)
- [Roadmap](../docs/roadmap.md)

El servicio acepta y devuelve `X-Correlation-Id`. Los errores usan `{"error":"..."}`; las
validaciones incluyen `fields`. Sin regla aplicable responde `409` y sin politica activa,
`404`. Healthcheck: `/actuator/health`. El Dockerfile se construye desde la raiz con
`docker build -f policies-service/Dockerfile .`.
