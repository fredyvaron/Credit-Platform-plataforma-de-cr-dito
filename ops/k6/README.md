# Pruebas de carga con k6

Escenarios de humo, carga, flujo de escritura y estrés para la plataforma de créditos.
Todas las peticiones pasan por el gateway (`/api/**`) para ejercitar autenticación,
enrutamiento y cortacircuitos tal como en un despliegue real.

## Requisitos

- [k6](https://k6.io/) v0.50+ (`brew install k6`).
- Stack levantado con `docker compose --env-file .env.local up -d`.
- Un usuario aprovisionado. `write-flow.js` requiere rol **ASESOR_COMERCIAL** y su
  `officeId`; `smoke.js` y `stress.js` funcionan con el asesor; `load.js` conviene
  ejecutarlo con un rol de lectura amplia (`GERENTE_RIESGO`/`ANALISTA_RIESGOS`) porque
  consulta `/api/policies/current`. El script `scripts/create-local-env.sh` no crea
  usuarios: use el bootstrap de administrador de RR.HH.
  (`BOOTSTRAP_ADMIN_USERNAME` / `BOOTSTRAP_ADMIN_PASSWORD`) y luego
  `/api/auth/admin/users` para crear el asesor.

## Variables de entorno

| Variable | Obligatoria | Descripción |
| --- | --- | --- |
| `K6_USERNAME` | sí | Usuario para autenticarse. |
| `K6_PASSWORD` | sí | Contraseña del usuario. |
| `BASE_URL` | no | Base del gateway. Por defecto `http://localhost:8080`. |
| `OFFICE_ID` | solo write-flow | Oficina del usuario; por defecto `1`. |
| `K6_CLIENT_BIRTH_DATE` | no | Fecha de nacimiento de clientes de prueba; por defecto `1990-05-17`. |

## Escenarios

| Script | Objetivo | Carga |
| --- | --- | --- |
| `smoke.js` | Validar gateway, login y lecturas básicas. | 1 VU, 30 s. |
| `load.js` | Carga sostenida de lectura. | 10 VU, ~2 min. |
| `write-flow.js` | Crear cliente y solicitar crédito. | 3 VU, 45 s. |
| `stress.js` | Estrés para hallar saturación. | hasta 50 VU, ~3 min. |

## Ejecución

```bash
export K6_USERNAME='asesor.demo'
export K6_PASSWORD='...'

# Humo
k6 run ops/k6/smoke.js

# Carga (rol de lectura amplia; con salida a Prometheus remoto opcional)
k6 run -e BASE_URL=http://localhost:8080 -e K6_USERNAME=riesgo ops/k6/load.js

# Flujo de escritura (indique la oficina del asesor)
k6 run -e OFFICE_ID=1 ops/k6/write-flow.js

# Estrés (solo en entorno de pruebas)
k6 run ops/k6/stress.js
```

Para exportar métricas al Prometheus del stack, use
`K6_PROMETHEUS_RW_SERVER_URL=http://localhost:9090/api/v1/write k6 run -o experimental-prometheus-rw ...`
(requiere el build de k6 con soporte de escritura remota de Prometheus).

## Umbrales

- `smoke`: `http_req_failed < 1%`, `p(95) < 1.5 s`.
- `load`: `http_req_failed < 2%`, `p(95) < 800 ms`, `p(99) < 1.5 s`.
- `write-flow`: `http_req_failed < 5%`, `p(95) < 4 s`, `checks > 95%`.
- `stress`: `http_req_failed < 10%`, `p(95) < 3 s`.

## Buenas prácticas

- No ejecutar `stress.js` ni `write-flow.js` contra producción.
- `write-flow.js` crea datos de prueba identificables (`K6-*`) e idempotentes por iteración.
- Ejecute primero `smoke.js`; si falla, revise credenciales y salud del stack antes de escalar.
- Los umbrales son de referencia para el beta local; ajústelos según la infraestructura real.
