import http from 'k6/http';
import { check, sleep } from 'k6';
import { BASE_URL, getJson, login } from './lib/common.js';

/**
 * Humo: valida que el gateway, el login y las lecturas principales respondan.
 * Ejecutar contra un stack recién levantado con datos mínimos.
 */
export const options = {
  vus: 1,
  duration: '30s',
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<1500'],
  },
};

export function setup() {
  return login();
}

export default function (session) {
  const health = http.get(`${BASE_URL}/actuator/health`, { tags: { endpoint: 'health' } });
  check(health, { 'health responde 200': (r) => r.status === 200 });

  getJson('/api/clients', session.token);
  getJson('/api/credits', session.token);
  sleep(1);
}
