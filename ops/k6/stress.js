import { sleep } from 'k6';
import { getJson, login } from './lib/common.js';

/**
 * Estrés: sube la concurrencia por encima de la carga normal para encontrar
 * el punto de saturación y validar que el gateway degrada con 503 controlados.
 * No usar en producción sin ventana de mantenimiento.
 */
export const options = {
  scenarios: {
    estres: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '30s', target: 20 },
        { duration: '1m', target: 50 },
        { duration: '1m', target: 50 },
        { duration: '30s', target: 0 },
      ],
      gracefulRampDown: '15s',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.10'],
    http_req_duration: ['p(95)<3000'],
  },
};

export function setup() {
  return login();
}

export default function (session) {
  getJson('/api/clients', session.token);
  getJson('/api/credits', session.token);
  sleep(1);
}
