import http from 'k6/http';
import { check, sleep } from 'k6';
import { BASE_URL, authHeaders, login } from './lib/common.js';

/**
 * Flujo de escritura: crea un cliente y solicita un crédito.
 * Usa documentos e Idempotency-Key únicos por iteración para evitar conflictos.
 * El usuario debe ser ASESOR_COMERCIAL y pertenecer a OFFICE_ID.
 */
export const options = {
  scenarios: {
    escrituras: {
      executor: 'constant-vus',
      vus: 3,
      duration: '45s',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.05'],
    http_req_duration: ['p(95)<4000'],
    checks: ['rate>0.95'],
  },
};

export function setup() {
  return login();
}

export default function (session) {
  const officeId = Number(__ENV.OFFICE_ID || 1);
  const birthDate = __ENV.K6_CLIENT_BIRTH_DATE || '1990-05-17';
  const unique = `${__VU}-${__ITER}-${Date.now()}`;
  const documentNumber = `K6-${unique}`;

  const clientResponse = http.post(
    `${BASE_URL}/api/clients`,
    JSON.stringify({
      documentNumber,
      fullName: `Cliente K6 ${unique}`,
      email: `k6-${unique}@example.com`,
      phone: '3000000000',
      officeId,
      birthDate,
      clientType: 'PERSONA_NATURAL',
    }),
    { headers: authHeaders(session.token), tags: { endpoint: 'create-client' } },
  );
  const clientCreated = check(clientResponse, { 'cliente creado': (r) => r.status === 200 });
  if (!clientCreated) {
    sleep(1);
    return;
  }
  const client = clientResponse.json();

  const creditResponse = http.post(
    `${BASE_URL}/api/credits`,
    JSON.stringify({
      clientId: client.id,
      requestedAmount: 1000000,
      termMonths: 12,
      amortizationMethod: 'FRENCH',
      monthlyIncome: 3000000,
      otherMonthlyObligations: 0,
      incomeProofReference: `k6/${unique}.pdf`,
      pep: false,
      foreignTaxResident: false,
      coDebtor: null,
    }),
    {
      headers: authHeaders(session.token, { 'Idempotency-Key': `k6-${unique}` }),
      tags: { endpoint: 'create-credit' },
    },
  );
  check(creditResponse, { 'crédito solicitado': (r) => r.status === 200 || r.status === 201 });
  sleep(1);
}
