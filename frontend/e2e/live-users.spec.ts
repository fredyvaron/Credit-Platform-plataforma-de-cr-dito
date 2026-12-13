import { createHash } from 'node:crypto';
import { APIRequestContext, Page, expect, request as requestFactory, test } from '@playwright/test';

/**
 * Documento único cuyo score en el buró simulado cae en [min, max]. Replica SimulatedBureauClient
 * (SHA-256 del documento normalizado, primeros 4 bytes) para que el grupo de riesgo sea determinista.
 */
function documentWithBureauScore(prefix: string, min: number, max: number): string {
  const base = prefix.replace(/[\s.-]/g, '').toUpperCase();
  for (let n = 0; n < 100000; n++) {
    const doc = `${base}${n}`;
    const value = createHash('sha256').update(doc).digest().readUInt32BE(0);
    const score = value % 20 === 0 ? 0 : 150 + (value % 850);
    if (score >= min && score <= max) {
      return doc;
    }
  }
  throw new Error(`No se encontró documento con score entre ${min} y ${max}`);
}

type MonitoredWindow = Window & { __cspViolations?: string[] };

interface LoginResponse {
  token: string;
  role: string;
  officeCode: string | null;
}

interface Office {
  id: number;
  code: string;
}

interface PolicyConfiguration {
  policyName: string;
  minScore: number;
  maxAmountAutoApprove: number;
  changeReason: string;
  lowRiskMinScore: number;
  mediumRiskMinScore: number;
  defaultAmortizationMethod: string;
  lowRiskAnnualRate: number;
  mediumRiskAnnualRate: number;
  highRiskAnnualRate: number;
  minimumMonthlyIncome: number;
  maxPaymentToIncomeRatio: number;
  maxDebtToIncomeRatio: number;
  requireCodebtorBelowMinimumIncome: boolean;
  approvalRules: {
    minAmount: number;
    maxAmount: number | null;
    officeCode: string | null;
    officeRiskLevel: string | null;
    clientRiskLevel: string | null;
    requiredRole: string;
    officeScoped: boolean;
    priority: number;
    active: boolean;
  }[];
}

interface CurrentPolicy extends PolicyConfiguration {
  id: number;
  revision: number;
  updatedAt: string;
}

interface Client {
  id: number;
  documentNumber: string;
  fullName: string;
}

interface Credit {
  id: number;
  clientId: number;
  status: string;
  clientRiskLevel: string | null;
  riskResult: string | null;
  requiredApprovalRole: string | null;
  overrideApplied: boolean;
  approvalReason: string | null;
  amortizationMethod: string | null;
  annualInterestRate: number | null;
  totalInterest: number | null;
  totalPayable: number | null;
  planFrozenAt: string | null;
  financialDecision: string | null;
  complianceStatus: string | null;
  installments: { installmentNumber: number; total: number }[];
}

interface Risk {
  creditRequestId: number;
  score: number | null;
  manualReason?: string | null;
  result: string;
}

interface LiveFixtures {
  manualCredit: Credit;
  analystApprovalCredit: Credit;
  managerApprovalCredit: Credit;
  overrideCredit: Credit;
  cashierCredit: Credit;
  analystCreditReject: Credit;
  subgerenteDisburseCredit: Credit;
  directorRejectCredit: Credit;
  stamp: string;
}

const password = process.env['SMOKE_DEMO_PASSWORD'] ?? '';
const baseURL = process.env['E2E_BASE_URL'] ?? 'http://127.0.0.1:8088';
const liveDescribe = password ? test.describe : test.describe.skip;

async function monitorPage(page: Page): Promise<() => Promise<void>> {
  const errors: string[] = [];
  page.on('pageerror', (error) => errors.push(`pageerror: ${error.message}`));
  page.on('console', (message) => {
    if (message.type() === 'error') {
      errors.push(`console: ${message.text()}`);
    }
  });

  await page.addInitScript(() => {
    const target = window as MonitoredWindow;
    target.__cspViolations = [];
    document.addEventListener('securitypolicyviolation', (event) => {
      target.__cspViolations?.push(
        `${event.effectiveDirective} bloqueó ${event.blockedURI || 'inline'}`,
      );
    });
  });

  return async () => {
    await page.evaluate(
      () => new Promise<void>((resolve) => requestAnimationFrame(() => resolve())),
    );
    const violations = await page.evaluate(() => (window as MonitoredWindow).__cspViolations ?? []);
    expect(errors, `Errores de navegador:\n${errors.join('\n')}`).toEqual([]);
    expect(violations, `Violaciones CSP:\n${violations.join('\n')}`).toEqual([]);
  };
}

async function login(page: Page, username: string): Promise<void> {
  await page.goto('/login');
  await expect(page.getByRole('heading', { name: 'Iniciar sesión' })).toBeVisible();
  await page.getByLabel('Usuario').fill(username);
  await page.getByLabel('Contraseña', { exact: true }).fill(password);
  await page.getByRole('button', { name: 'Ingresar', exact: true }).click();
  await expect(page).toHaveURL(/\/credits$/, { timeout: 20_000 });
  await expect(page.getByRole('heading', { name: 'Solicitudes de crédito' })).toBeVisible();
  await expect(page.getByText('Modo demostración.', { exact: false })).toHaveCount(0);
}

async function openCredit(page: Page, id: number): Promise<void> {
  await page.getByRole('link', { name: 'Solicitudes', exact: true }).first().click();
  await expect(page.getByRole('heading', { name: 'Solicitudes de crédito' })).toBeVisible();
  await page.getByLabel('Buscar').fill(String(id));
  await page.getByRole('link', { name: `Ver solicitud ${id}`, exact: true }).click();
  await expect(page.getByRole('heading', { name: `Solicitud #${id}` })).toBeVisible();
}

async function approveCredit(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Aprobar', exact: true }).click();
  const dialog = page.getByRole('dialog');
  await expect(dialog.getByRole('heading', { name: 'Aprobar solicitud' })).toBeVisible();
  await dialog.getByRole('button', { name: 'Aprobar', exact: true }).click();
  await expect(page.locator('.header-meta .status')).toHaveText('Aprobada');
}

async function rejectCredit(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Rechazar', exact: true }).click();
  const dialog = page.getByRole('dialog');
  await expect(dialog.getByRole('heading', { name: 'Rechazar solicitud' })).toBeVisible();
  await dialog.getByLabel('Motivo del rechazo').fill('Información de soporte incompleta');
  await dialog.getByRole('button', { name: 'Rechazar', exact: true }).click();
  await expect(page.locator('.header-meta .status')).toHaveText('Rechazada');
}

async function disburseCredit(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Desembolsar', exact: true }).click();
  const dialog = page.getByRole('dialog');
  await expect(dialog.getByRole('heading', { name: 'Desembolsar solicitud' })).toBeVisible();
  await dialog.getByRole('button', { name: 'Desembolsar', exact: true }).click();
  await expect(page.locator('.header-meta .status')).toHaveText('Desembolsada');
}

async function loginToken(api: APIRequestContext, username: string): Promise<string> {
  const response = await api.post('/api/auth/login', {
    data: { username, password },
  });
  if (!response.ok()) {
    throw new Error(`Login API falló para ${username}: ${response.status()}`);
  }
  const body = (await response.json()) as LoginResponse;
  return body.token;
}

async function apiCall<T>(
  api: APIRequestContext,
  token: string,
  method: 'GET' | 'POST' | 'PUT',
  path: string,
  data?: unknown,
): Promise<T> {
  const response = await api.fetch(path, {
    method,
    headers: { Authorization: `Bearer ${token}` },
    data,
  });
  const body = await response.text();
  if (!response.ok()) {
    throw new Error(`${method} ${path} falló: ${response.status()} ${body}`);
  }
  return JSON.parse(body) as T;
}

async function getCredit(api: APIRequestContext, token: string, id: number): Promise<Credit> {
  return apiCall<Credit>(api, token, 'GET', `/api/credits/${id}`);
}

liveDescribe('E2E real con los 8 usuarios demo', () => {
  test.describe.configure({ mode: 'serial' });
  test.setTimeout(120_000);

  let api: APIRequestContext;
  let fixtures: LiveFixtures;
  let tokenAsesor: string;
  let tokenAnalista: string;
  let tokenGerente: string;
  let tokenRiesgo: string;
  let previousPolicy: PolicyConfiguration | null = null;

  test.beforeAll(async () => {
    api = await requestFactory.newContext({ baseURL });
    tokenRiesgo = await loginToken(api, 'riesgo');
    tokenAsesor = await loginToken(api, 'asesor');
    tokenAnalista = await loginToken(api, 'analista');
    tokenGerente = await loginToken(api, 'gerente');

    const currentPolicy = await apiCall<CurrentPolicy>(
      api,
      tokenRiesgo,
      'GET',
      '/api/policies/current',
    );
    previousPolicy = {
      policyName: currentPolicy.policyName,
      minScore: currentPolicy.minScore,
      maxAmountAutoApprove: currentPolicy.maxAmountAutoApprove,
      changeReason: 'Restaurar configuración E2E',
      lowRiskMinScore: currentPolicy.lowRiskMinScore,
      mediumRiskMinScore: currentPolicy.mediumRiskMinScore,
      defaultAmortizationMethod: currentPolicy.defaultAmortizationMethod,
      lowRiskAnnualRate: currentPolicy.lowRiskAnnualRate,
      mediumRiskAnnualRate: currentPolicy.mediumRiskAnnualRate,
      highRiskAnnualRate: currentPolicy.highRiskAnnualRate,
      minimumMonthlyIncome: currentPolicy.minimumMonthlyIncome,
      maxPaymentToIncomeRatio: currentPolicy.maxPaymentToIncomeRatio,
      maxDebtToIncomeRatio: currentPolicy.maxDebtToIncomeRatio,
      requireCodebtorBelowMinimumIncome: currentPolicy.requireCodebtorBelowMinimumIncome,
      approvalRules: currentPolicy.approvalRules.map(
        ({
          minAmount,
          maxAmount,
          officeCode,
          officeRiskLevel,
          clientRiskLevel,
          requiredRole,
          officeScoped,
          priority,
          active,
        }) => ({
          minAmount,
          maxAmount,
          officeCode,
          officeRiskLevel,
          clientRiskLevel,
          requiredRole,
          officeScoped,
          priority,
          active,
        }),
      ),
    };

    const offices = await apiCall<Office[]>(api, tokenAsesor, 'GET', '/api/offices');
    const central = offices.find((office) => office.code === 'CENTRAL');
    if (!central) {
      throw new Error('No existe la oficina demo CENTRAL');
    }

    const stamp = `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 7)}`;
    const testPolicy: PolicyConfiguration = {
      policyName: `Política E2E ${stamp}`,
      minScore: 0,
      maxAmountAutoApprove: 100,
      changeReason: `Configuración E2E ${stamp}`,
      lowRiskMinScore: 80,
      mediumRiskMinScore: 60,
      defaultAmortizationMethod: 'FRENCH',
      lowRiskAnnualRate: 10,
      mediumRiskAnnualRate: 20,
      highRiskAnnualRate: 30,
      minimumMonthlyIncome: 1000000,
      maxPaymentToIncomeRatio: 30,
      maxDebtToIncomeRatio: 40,
      requireCodebtorBelowMinimumIncome: true,
      approvalRules: [
        {
          minAmount: 0,
          maxAmount: null,
          officeCode: null,
          officeRiskLevel: null,
          clientRiskLevel: null,
          requiredRole: 'GERENTE_RIESGO',
          officeScoped: false,
          priority: 0,
          active: true,
        },
        {
          minAmount: 0,
          maxAmount: 5000,
          officeCode: 'CENTRAL',
          officeRiskLevel: 'MEDIUM',
          clientRiskLevel: 'HIGH',
          requiredRole: 'ANALISTA_RIESGOS',
          officeScoped: false,
          priority: 20,
          active: true,
        },
        {
          minAmount: 5000.01,
          maxAmount: 10000,
          officeCode: 'CENTRAL',
          officeRiskLevel: 'MEDIUM',
          clientRiskLevel: 'HIGH',
          requiredRole: 'GERENTE_SUCURSAL',
          officeScoped: true,
          priority: 10,
          active: true,
        },
      ],
    };
    await apiCall(api, tokenRiesgo, 'PUT', '/api/policies/current', testPolicy);

    // GR5 (401-500): riesgo alto con revisión manual en los grupos por defecto.
    const clientDocument = documentWithBureauScore(`E2E-${stamp}`, 401, 500);
    const clientName = `Cliente E2E ${stamp}`;
    const client = await apiCall<Client>(api, tokenAsesor, 'POST', '/api/clients', {
      documentNumber: clientDocument,
      fullName: clientName,
      email: `e2e-${stamp}@example.test`,
      phone: '3000000000',
      officeId: central.id,
      clientType: 'PERSONA_NATURAL',
      birthDate: '1990-05-15',
    });

    const createCredit = async (amount: number): Promise<Credit> => {
      const credit = await apiCall<Credit>(api, tokenAsesor, 'POST', '/api/credits', {
        clientId: client.id,
        requestedAmount: amount,
        termMonths: 12,
        monthlyIncome: 2000000,
        otherMonthlyObligations: 0,
        incomeProofReference: `e2e/${stamp}/ingresos.pdf`,
        pep: false,
        foreignTaxResident: false,
      });
      if (
        credit.status !== 'UNDER_RISK_REVIEW' ||
        credit.riskResult !== 'MANUAL_REVIEW' ||
        credit.clientRiskLevel !== 'HIGH' ||
        credit.amortizationMethod !== 'FRENCH' ||
        credit.annualInterestRate !== 30 ||
        credit.financialDecision !== 'PASS' ||
        credit.totalPayable === null
      ) {
        throw new Error(
          `Solicitud inesperada: estado=${credit.status}, riesgo=${credit.riskResult}, nivel=${credit.clientRiskLevel}, método=${credit.amortizationMethod}, tasa=${credit.annualInterestRate}, capacidad=${credit.financialDecision}`,
        );
      }
      return credit;
    };

    const manualCredit = await createCredit(1000);
    const analystApprovalCredit = await createCredit(1000);
    const managerApprovalCredit = await createCredit(6000);
    const overrideCredit = await createCredit(6000);
    const cashierCredit = await createCredit(1000);
    const analystCreditReject = await createCredit(1000);
    const subgerenteDisburseCredit = await createCredit(6000);
    const directorRejectCredit = await createCredit(1000);

    await apiCall(api, tokenAnalista, 'POST', `/api/credits/${cashierCredit.id}/approve`, {});
    await apiCall(
      api,
      tokenGerente,
      'POST',
      `/api/credits/${subgerenteDisburseCredit.id}/approve`,
      {},
    );

    fixtures = {
      manualCredit,
      analystApprovalCredit,
      managerApprovalCredit,
      overrideCredit,
      cashierCredit,
      analystCreditReject,
      subgerenteDisburseCredit,
      directorRejectCredit,
      stamp,
    };
  });

  test.afterAll(async () => {
    if (api && tokenRiesgo && previousPolicy !== null) {
      await apiCall<unknown>(api, tokenRiesgo, 'PUT', '/api/policies/current', previousPolicy);
    }
    await api?.dispose();
  });

  test('GERENTE_RIESGO inicia sin oficina y aprueba con anulación auditada', async ({ page }) => {
    const assertClean = await monitorPage(page);
    await login(page, 'riesgo');
    await expect(page.getByText('Sin oficina asignada')).toBeVisible();

    await page.getByRole('link', { name: 'Políticas', exact: true }).first().click();
    await expect(page.getByRole('heading', { name: 'Política de riesgo' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Ver historial' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Editar política' })).toBeVisible();

    await openCredit(page, fixtures.overrideCredit.id);
    await page.getByRole('button', { name: 'Aprobar', exact: true }).click();
    const dialog = page.getByRole('dialog');
    await expect(dialog.getByRole('heading', { name: 'Anular regla de aprobación' })).toBeVisible();
    await dialog.getByLabel('Motivo de la anulación').fill(`Excepción E2E ${fixtures.stamp}`);
    await dialog.getByRole('button', { name: 'Aprobar con anulación' }).click();
    await expect(page.locator('.header-meta .status')).toHaveText('Aprobada');

    const credit = await getCredit(api, tokenRiesgo, fixtures.overrideCredit.id);
    expect(credit.overrideApplied).toBe(true);
    expect(credit.approvalReason).toBe(`Excepción E2E ${fixtures.stamp}`);
    await assertClean();
  });

  test('ASESOR_COMERCIAL crea cliente y solicitud desde la consola', async ({ page }) => {
    const assertClean = await monitorPage(page);
    await login(page, 'asesor');

    await page.getByRole('link', { name: 'Clientes', exact: true }).first().click();
    await expect(page.getByRole('heading', { name: 'Clientes' })).toBeVisible();
    await page.getByRole('button', { name: 'Nuevo cliente' }).click();

    const runId = `${fixtures.stamp}-${Date.now().toString(36)}`;
    const document = `UI-${runId}`;
    const name = `Cliente UI ${runId}`;
    const dialog = page.getByRole('dialog');
    await dialog.getByLabel('Número de documento').fill(document);
    await dialog.getByLabel('Nombre completo').fill(name);
    await dialog.getByLabel('Fecha de nacimiento').fill('1990-05-15');
    await dialog.getByLabel('Correo electrónico').fill(`ui-${runId}@example.test`);
    await dialog.getByLabel('Teléfono').fill('3001112233');
    await dialog.getByRole('combobox', { name: 'Oficina' }).click();
    await page.getByRole('option', { name: /CENTRAL/ }).click();
    await dialog.getByRole('button', { name: 'Crear cliente' }).click();
    await expect(dialog).toBeHidden();

    await page.getByLabel('Buscar cliente').fill(document);
    await expect(page.locator('.desktop-table').getByText(name, { exact: true })).toBeVisible();

    await page.getByRole('link', { name: 'Solicitudes', exact: true }).first().click();
    await page.getByRole('link', { name: 'Nueva solicitud' }).click();
    await expect(page.getByRole('heading', { name: 'Nueva solicitud' })).toBeVisible();
    await page.getByRole('combobox', { name: 'Cliente' }).click();
    await page.getByRole('option', { name: new RegExp(name) }).click();
    await page.getByLabel('Monto solicitado').fill('1000');
    await page.getByLabel('Plazo en meses').fill('12');
    await page.getByLabel('Ingreso mensual del solicitante').fill('2000000');
    await page.getByLabel('Otras obligaciones mensuales').fill('0');
    await page.getByLabel('Referencia del soporte de ingresos').fill('e2e/ui/ingresos.pdf');
    await page.getByRole('combobox', { name: 'Método de amortización' }).click();
    await page.getByRole('option', { name: /Alemán/ }).click();
    await page.getByRole('button', { name: 'Crear y evaluar' }).click();

    await expect(page.getByRole('heading', { name: /Solicitud #\d+/ })).toBeVisible();
    await expect(page.locator('.header-meta .status')).toHaveText('En revisión de riesgo');
    await expect(page.getByText(name).first()).toBeVisible();
    await expect(page.getByText('Alemán (capital fijo)')).toBeVisible();
    await expect(
      page.locator('.detail-item', { hasText: 'Tasa anual' }).getByText('30%'),
    ).toBeVisible();
    await expect(page.getByText('Capacidad viable').first()).toBeVisible();
    await expect(page.locator('.desktop-table tbody tr')).toHaveCount(12);
    await expect(page.getByText(/Previsualización del cronograma/)).toBeVisible();

    const clients = await apiCall<Client[]>(api, tokenAsesor, 'GET', '/api/clients');
    const created = clients.find((client) => client.documentNumber === document);
    expect(created?.fullName).toBe(name);
    await assertClean();
  });

  test('ANALISTA_RIESGOS registra evaluación manual y aprueba su regla', async ({ page }) => {
    const assertClean = await monitorPage(page);
    await login(page, 'analista');

    await page.getByRole('link', { name: 'Riesgos', exact: true }).first().click();
    await expect(page.getByRole('heading', { name: 'Evaluaciones de riesgo' })).toBeVisible();
    await page.getByRole('link', { name: 'Evaluación manual' }).click();
    await expect(page.getByRole('heading', { name: 'Evaluación manual de riesgo' })).toBeVisible();
    await page.getByRole('combobox', { name: 'Solicitud' }).click();
    await page.getByRole('option', { name: new RegExp(`#${fixtures.manualCredit.id}\\b`) }).click();
    await page.getByLabel('Motivo de la decisión').fill('Soportes de ingreso revisados por el analista');
    await page.getByRole('button', { name: 'Registrar evaluación' }).click();
    await expect(page.getByRole('heading', { name: 'Evaluaciones de riesgo' })).toBeVisible();
    await page.getByLabel('Buscar por solicitud').fill(String(fixtures.manualCredit.id));
    await expect(page.locator('.desktop-table').getByText('Soportes de ingreso revisados por el analista')).toBeVisible();

    const risks = await apiCall<Risk[]>(api, tokenAnalista, 'GET', '/api/risks');
    expect(
      risks.find(
        (risk) =>
          risk.creditRequestId === fixtures.manualCredit.id &&
          risk.manualReason === 'Soportes de ingreso revisados por el analista' &&
          risk.result === 'MANUAL_REVIEW',
      ),
    ).toBeTruthy();

    await openCredit(page, fixtures.analystApprovalCredit.id);
    await approveCredit(page);
    const credit = await getCredit(api, tokenAnalista, fixtures.analystApprovalCredit.id);
    expect(credit.status).toBe('APPROVED');
    expect(credit.planFrozenAt).not.toBeNull();
    expect(credit.installments).toHaveLength(12);
    await assertClean();
  });

  test('GERENTE_SUCURSAL aprueba la solicitud de su regla', async ({ page }) => {
    const assertClean = await monitorPage(page);
    await login(page, 'gerente');
    await openCredit(page, fixtures.managerApprovalCredit.id);
    await approveCredit(page);

    const credit = await getCredit(api, tokenGerente, fixtures.managerApprovalCredit.id);
    expect(credit.status).toBe('APPROVED');
    expect(credit.requiredApprovalRole).toBe('GERENTE_SUCURSAL');
    await assertClean();
  });

  test('CAJERO desembolsa una solicitud aprobada', async ({ page }) => {
    const assertClean = await monitorPage(page);
    await login(page, 'cajero');
    await openCredit(page, fixtures.cashierCredit.id);
    await disburseCredit(page);
    await assertClean();
  });

  test('ANALISTA_CREDITO rechaza una solicitud en revisión', async ({ page }) => {
    const assertClean = await monitorPage(page);
    await login(page, 'analista_credito');
    await openCredit(page, fixtures.analystCreditReject.id);
    await rejectCredit(page);
    const credit = await getCredit(api, tokenAnalista, fixtures.analystCreditReject.id);
    expect(credit.rejectionReason).toBe('Información de soporte incompleta');
    expect(credit.rejectedBy).toBe('analista_credito');
    expect(credit.rejectedAt).not.toBeNull();
    await assertClean();
  });

  test('SUBGERENTE_SUCURSAL desembolsa una solicitud aprobada', async ({ page }) => {
    const assertClean = await monitorPage(page);
    await login(page, 'subgerente');
    await openCredit(page, fixtures.subgerenteDisburseCredit.id);
    await disburseCredit(page);
    await assertClean();
  });

  test('DIRECTOR_SUCURSAL rechaza una solicitud en revisión', async ({ page }) => {
    const assertClean = await monitorPage(page);
    await login(page, 'director');
    await openCredit(page, fixtures.directorRejectCredit.id);
    await rejectCredit(page);
    await assertClean();
  });
});
