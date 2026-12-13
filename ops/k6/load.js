import { sleep } from 'k6';
import { getJson, login } from './lib/common.js';

/**
 * Carga de lectura sostenida sobre los endpoints de consulta.
 * Objetivo: detectar degradación del gateway y de los servicios de solo lectura.
 */
export const options = {
  scenarios: {
    lecturas: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '30s', target: 10 },
        { duration: '1m', target: 10 },
        { duration: '20s', target: 0 },
      ],
      gracefulRampDown: '10s',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.02'],
    http_req_duration: ['p(95)<800', 'p(99)<1500'],
  },
};

export function setup() {
  return login();
}

export default function (session) {
  getJson('/api/clients', session.token);
  getJson('/api/credits', session.token);
  getJson('/api/offices', session.token);
  getJson('/api/employees', session.token);
  getJson('/api/policies/current', session.token);
  sleep(1);
}
