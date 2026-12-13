import http from 'k6/http';
import { check } from 'k6';

/** Base del stack (gateway). Sobrescriba con -e BASE_URL=https://host */
export const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

/**
 * Autentica contra el gateway y devuelve el token JWT.
 * Requiere K6_USERNAME y K6_PASSWORD de un usuario ya aprovisionado.
 */
export function login() {
  const username = __ENV.K6_USERNAME;
  const password = __ENV.K6_PASSWORD;
  if (!username || !password) {
    throw new Error('Defina K6_USERNAME y K6_PASSWORD para ejecutar las pruebas de carga');
  }
  const response = http.post(
    `${BASE_URL}/api/auth/login`,
    JSON.stringify({ username, password }),
    { headers: { 'Content-Type': 'application/json' }, tags: { endpoint: 'login' } },
  );
  check(response, { 'login responde 200': (r) => r.status === 200 });
  if (response.status !== 200) {
    throw new Error(`Login falló (${response.status}). Revise credenciales y el stack.`);
  }
  const session = response.json();
  return { token: session.token, role: session.role, officeCode: session.officeCode };
}

export function authHeaders(token, extra) {
  return Object.assign(
    {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
    },
    extra || {},
  );
}

/** GET autenticado que registra una comprobación por endpoint. */
export function getJson(path, token) {
  const response = http.get(`${BASE_URL}${path}`, {
    headers: authHeaders(token),
    tags: { endpoint: path },
  });
  check(response, { [`GET ${path} responde 200`]: (r) => r.status === 200 });
  return response;
}
