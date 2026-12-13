import { DemoStore } from './demo-store.service';
import {
  CoDebtorRequest,
  ClientRequest,
  CreateCreditRequest,
  EmployeeRequest,
  OrganizationProfileRequest,
  PolicyRequest,
  Session,
} from '../models/models';

function session(
  role: Session['role'],
  officeCode = 'BOG-01',
  username = `demo.${role.toLowerCase()}`,
): Session {
  return { username, role, officeCode, token: null, demo: true };
}

function createRequest(overrides: Partial<CreateCreditRequest> = {}): CreateCreditRequest {
  return {
    clientId: 1,
    requestedAmount: 8_500_000,
    termMonths: 36,
    amortizationMethod: null,
    monthlyIncome: 4_000_000,
    otherMonthlyObligations: 0,
    incomeProofReference: 'soporte/ingreso.pdf',
    pep: false,
    foreignTaxResident: false,
    coDebtor: null,
    ...overrides,
  };
}

function coDebtorRequest(overrides: Partial<CoDebtorRequest> = {}): CoDebtorRequest {
  return {
    fullName: 'Codeudor Demo',
    documentNumber: '900000001',
    monthlyIncome: 2_000_000,
    otherMonthlyObligations: 0,
    incomeProofReference: 'soporte/codeudor.pdf',
    consent: true,
    pep: false,
    foreignTaxResident: false,
    ...overrides,
  };
}

function policyRequest(overrides: Partial<PolicyRequest> = {}): PolicyRequest {
  return {
    policyName: 'Política demo',
    minScore: 55,
    maxAmountAutoApprove: 5_000_000,
    lowRiskMinScore: 80,
    mediumRiskMinScore: 60,
    defaultAmortizationMethod: 'FRENCH',
    lowRiskAnnualRate: 12,
    mediumRiskAnnualRate: 18,
    highRiskAnnualRate: 24,
    minimumMonthlyIncome: 1_750_905,
    maxPaymentToIncomeRatio: 30,
    maxDebtToIncomeRatio: 40,
    requireCodebtorBelowMinimumIncome: true,
    changeReason: 'Ajuste de prueba',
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
    ],
    ...overrides,
  };
}

function profileRequest(
  overrides: Partial<OrganizationProfileRequest> = {},
): OrganizationProfileRequest {
  return {
    legalName: ' Entidad Demo S.A. ',
    tradeName: ' Crédito Fácil ',
    nit: ' 900123456-1 ',
    address: ' Calle 26 # 13-45 ',
    municipality: ' Bogotá D.C. ',
    department: ' Cundinamarca ',
    phone: ' 6015550101 ',
    email: ' contacto@example.com ',
    website: ' www.example.com ',
    schedules: [
      { dayOfWeek: 1, openingTime: '08:00', closingTime: '17:00', active: true },
      { dayOfWeek: 7, openingTime: '00:00', closingTime: '00:00', active: false },
    ],
    ...overrides,
  };
}

describe('DemoStore', () => {
  it('creates clients as STANDARD and restricts segment changes with an audit trail', () => {
    const store = new DemoStore();
    const request: ClientRequest = {
      documentNumber: 'NEW-CLIENT',
      fullName: 'Cliente nuevo',
      email: 'new@example.com',
      phone: '3001234567',
      officeId: 1,
      birthDate: '1990-05-17',
      clientType: 'PERSONA_NATURAL',
    };
    const adviser = session('ASESOR_COMERCIAL');
    const created = store.createClient(request, adviser);
    expect(created.birthDate).toBe('1990-05-17');
    expect(() => store.registerClientBirthDate(created.id, '1980-01-01', adviser)).toThrowError(
      /ya tiene fecha de nacimiento/,
    );
    expect(created.segment).toBe('STANDARD');
    expect(
      store.updateClientContact(
        created.id,
        {
          email: 'updated@example.com',
          phone: '3007654321',
        },
        adviser,
      ).email,
    ).toBe('updated@example.com');
    expect(() =>
      store.updateClientContact(
        created.id,
        { email: 'forged@example.com', phone: '3000000000' },
        session('GERENTE_RIESGO'),
      ),
    ).toThrow('Solo ASESOR_COMERCIAL puede actualizar el contacto del cliente.');
    expect(() =>
      store.updateClientSegment(
        created.id,
        { segment: 'VIP', reason: 'Validación de riesgo' },
        session('ASESOR_COMERCIAL'),
      ),
    ).toThrow('Solo GERENTE_RIESGO puede cambiar el segmento del cliente.');

    const changed = store.updateClientSegment(
      created.id,
      { segment: 'VIP', reason: ' Validación de riesgo ' },
      session('GERENTE_RIESGO'),
    );
    expect(changed.segment).toBe('VIP');
    expect(store.clientSegmentAudits()[0]).toMatchObject({
      clientId: created.id,
      previousSegment: 'STANDARD',
      newSegment: 'VIP',
      changedBy: 'demo.gerente_riesgo',
      reason: 'Validación de riesgo',
    });
  });

  it('allows only HR administration to create, edit and deactivate employee records', () => {
    const store = new DemoStore();
    const request: EmployeeRequest = {
      documentNumber: 'EMP-TEST',
      fullName: 'Empleado Prueba',
      role: 'CAJERO',
      branchName: 'Sucursal Demo',
      officeId: 1,
    };
    expect(() => store.createEmployee(request, session('GERENTE_SUCURSAL'))).toThrow(
      'Solo ADMINISTRADOR_RRHH puede administrar empleados.',
    );

    const hr = session('ADMINISTRADOR_RRHH');
    const created = store.createEmployee(request, hr);
    expect(created.active).toBe(true);
    const updated = store.updateEmployee(
      created.id,
      { ...request, fullName: 'Empleado Actualizado' },
      hr,
    );
    expect(updated.fullName).toBe('Empleado Actualizado');
    const deactivated = store.deactivateEmployee(updated.id, hr);
    expect(deactivated.active).toBe(false);
    expect(deactivated.deactivatedBy).toBe(hr.username);
    expect(deactivated.deactivatedAt).not.toBeNull();
    expect(() => store.createEmployee({ ...request, role: 'GERENTE_RIESGO' }, hr)).toThrow(
      'Ese rol debe asignarse por un proceso privilegiado.',
    );
  });

  it('evaluates a new credit and resolves the office-scoped approval rule', () => {
    const store = new DemoStore();
    const created = store.createCredit(createRequest(), session('ASESOR_COMERCIAL'));

    expect(created.status).toBe('UNDER_RISK_REVIEW');
    expect(created.requiredApprovalRole).toBe('GERENTE_SUCURSAL');
    expect(created.approvalOfficeScoped).toBe(true);
    expect(created.riskScore).not.toBeNull();
    expect(created.amortizationMethod).toBe('FRENCH');
    expect(created.annualInterestRate).toBe(24);
    expect(created.installments).toHaveLength(36);
    expect(created.totalPayable).toBeGreaterThan(created.requestedAmount);
  });

  it('stores demo income documents after validating size, extension and binary signature', async () => {
    const store = new DemoStore();
    const file = new File(
      [new Uint8Array([0x25, 0x50, 0x44, 0x46, 0x2d, 0x31, 0x2e, 0x37])],
      'ingresos.pdf',
      { type: 'application/pdf' },
    );

    const uploaded = await store.uploadDocument(1, 'INCOME_PROOF', file, 'demo.asesor');

    expect(uploaded.originalFilename).toBe('ingresos.pdf');
    expect(uploaded.type).toBe('INCOME_PROOF');
    expect(store.documentsForCredit(1)).toEqual([uploaded]);
    expect(await store.documentContent(1, uploaded.id).text()).toContain('%PDF-');
    await expect(
      store.uploadDocument(
        1,
        'INCOME_PROOF',
        new File(['not a PDF'], 'fake.pdf', { type: 'application/pdf' }),
        'demo.asesor',
      ),
    ).rejects.toThrow('firma binaria');
  });

  it('records only the masked account and actual captured metadata in demo disbursements', () => {
    const store = new DemoStore();

    const disbursed = store.disburse(
      2,
      {
        bankName: 'Banco Demo',
        accountType: 'SAVINGS',
        accountNumber: '123456789012',
        transactionReference: 'REF-123',
        netAmount: 4_000_000,
      },
      'demo.cajero',
    );

    expect(disbursed.status).toBe('DISBURSED');
    expect(disbursed.disbursedBy).toBe('demo.cajero');
    expect(disbursed.disbursedAt).toBeTruthy();
    expect(disbursed.maskedDisbursementAccountNumber).toBe('**** 9012');
    expect(JSON.stringify(disbursed)).not.toContain('123456789012');
  });

  it('honors the requested amortization method and freezes the plan on approval', () => {
    const store = new DemoStore();
    const created = store.createCredit(
      createRequest({
        requestedAmount: 1_200_000,
        termMonths: 12,
        amortizationMethod: 'AMERICAN',
        monthlyIncome: 6_000_000,
      }),
      session('ASESOR_COMERCIAL'),
    );
    expect(created.amortizationMethod).toBe('AMERICAN');
    expect(created.installments[0].principal).toBe(0);
    expect(created.installments[11].principal).toBe(1_200_000);
    expect(created.planFrozenAt).toBeNull();

    const approved = store.approve(created.id, session('GERENTE_RIESGO'), 'Prueba');
    expect(approved.planFrozenAt).not.toBeNull();
    expect(approved.installments).toHaveLength(12);
  });

  it('rejects approval from the wrong role or office and supports audited override', () => {
    const store = new DemoStore();
    const created = store.createCredit(createRequest(), session('ASESOR_COMERCIAL'));

    expect(() => store.approve(created.id, session('ANALISTA_RIESGOS'), null)).toThrow(
      /requiere el rol GERENTE_SUCURSAL/,
    );
    expect(() => store.approve(created.id, session('GERENTE_SUCURSAL', 'MED-01'), null)).toThrow(
      /requiere aprobación de la oficina BOG-01/,
    );
    expect(() => store.approve(created.id, session('GERENTE_RIESGO'), ' ')).toThrow(
      /requiere un motivo/,
    );

    const approved = store.approve(
      created.id,
      session('GERENTE_RIESGO'),
      'Excepción aprobada por comité',
    );
    expect(approved.status).toBe('APPROVED');
    expect(approved.overrideApplied).toBe(true);
    expect(approved.approvalReason).toBe('Excepción aprobada por comité');
  });

  it('records a rejection reason and audit fields in demo mode', () => {
    const store = new DemoStore();

    expect(() => store.reject(1, session('ANALISTA_CREDITO'), '  ')).toThrow(/motivo/);

    const rejected = store.reject(
      1,
      session('ANALISTA_CREDITO'),
      '  Información financiera incompleta  ',
    );

    expect(rejected.status).toBe('REJECTED');
    expect(rejected.rejectedBy).toBe('demo.analista_credito');
    expect(rejected.rejectedAt).toEqual(expect.any(String));
    expect(rejected.rejectionReason).toBe('Información financiera incompleta');
    expect(store.credits().find((credit) => credit.id === 1)).toEqual(rejected);
  });

  it('only allows the risk manager to reject an approved demo credit', () => {
    const store = new DemoStore();

    expect(() => store.reject(2, session('ANALISTA_CREDITO'), 'Motivo válido')).toThrow(
      /Solo GERENTE_RIESGO/,
    );

    const rejected = store.reject(2, session('GERENTE_RIESGO'), 'Revisión extraordinaria');
    expect(rejected.status).toBe('REJECTED');
    expect(rejected.rejectionReason).toBe('Revisión extraordinaria');
  });

  it('validates policy thresholds, the change reason and the catch-all rule', () => {
    const store = new DemoStore();

    expect(() =>
      store.saveCurrentPolicy(
        policyRequest({ lowRiskMinScore: 50, mediumRiskMinScore: 60 }),
        session('GERENTE_RIESGO'),
      ),
    ).toThrow(/umbral bajo/);

    expect(() =>
      store.saveCurrentPolicy(policyRequest({ approvalRules: [] }), session('GERENTE_RIESGO')),
    ).toThrow(/regla general/);

    expect(() =>
      store.saveCurrentPolicy(policyRequest({ changeReason: '  ' }), session('GERENTE_RIESGO')),
    ).toThrow(/motivo/);
  });

  it('updates the current policy in place and denies policy changes to analysts', () => {
    const store = new DemoStore();
    const before = store.currentPolicy()!;

    expect(() =>
      store.saveCurrentPolicy(policyRequest({ minScore: 58 }), session('ANALISTA_RIESGOS')),
    ).toThrow(/Solo GERENTE_RIESGO/);

    const saved = store.saveCurrentPolicy(
      policyRequest({ minScore: 58, changeReason: 'Ajuste de umbrales' }),
      session('GERENTE_RIESGO'),
    );

    expect(saved.id).toBe(before.id);
    expect(saved.revision).toBe(before.revision + 1);
    expect(saved.minScore).toBe(58);
    expect(store.currentPolicy()?.minScore).toBe(58);
    expect(store.policyAudit().at(-1)?.action).toBe('UPDATED');
    expect(store.policyAudit().at(-1)?.reason).toBe('Ajuste de umbrales');
  });

  it('trims organization profile data and records the editor', () => {
    const store = new DemoStore();

    const saved = store.saveProfile(profileRequest(), session('GERENTE_SUCURSAL'));

    expect(saved.legalName).toBe('Entidad Demo S.A.');
    expect(saved.tradeName).toBe('Crédito Fácil');
    expect(saved.nit).toBe('900123456-1');
    expect(saved.phone).toBe('6015550101');
    expect(saved.updatedBy).toBe('demo.gerente_sucursal');
    expect(saved.updatedAt).toEqual(expect.any(String));
    expect(saved.schedules).toHaveLength(2);
    expect(store.organizationProfile()).toEqual(saved);
  });

  it('denies organization profile changes to unauthorized roles', () => {
    const store = new DemoStore();
    const before = store.organizationProfile();

    expect(() => store.saveProfile(profileRequest(), session('ANALISTA_RIESGOS'))).toThrow(
      /Solo GERENTE_RIESGO o GERENTE_SUCURSAL/,
    );
    expect(store.organizationProfile()).toEqual(before);
  });

  it('rejects duplicate organization schedule days without saving', () => {
    const store = new DemoStore();
    const before = store.organizationProfile();
    const request = profileRequest({
      schedules: [
        { dayOfWeek: 1, openingTime: '08:00', closingTime: '17:00', active: true },
        { dayOfWeek: 1, openingTime: '09:00', closingTime: '12:00', active: true },
      ],
    });

    expect(() => store.saveProfile(request, session('GERENTE_RIESGO'))).toThrow(
      /Cada día de la semana/,
    );
    expect(store.organizationProfile()).toEqual(before);
  });

  it('rejects invalid active organization schedule hours without saving', () => {
    const store = new DemoStore();
    const before = store.organizationProfile();
    const request = profileRequest({
      schedules: [{ dayOfWeek: 1, openingTime: '17:00', closingTime: '08:00', active: true }],
    });

    expect(() => store.saveProfile(request, session('GERENTE_RIESGO'))).toThrow(/hora de cierre/);
    expect(store.organizationProfile()).toEqual(before);
  });

  it('requires a co-debtor when the applicant income does not reach the policy minimum', () => {
    const store = new DemoStore();
    const created = store.createCredit(
      createRequest({ monthlyIncome: 1_200_000 }),
      session('ASESOR_COMERCIAL'),
    );

    expect(created.status).toBe('PENDING_CO_DEBTOR');
    expect(created.financialDecision).toBe('CO_DEBTOR_REQUIRED');
    expect(created.financialEvaluationReason).toContain('RCI');
    expect(created.coDebtor).toBeNull();
  });

  it('registers a co-debtor and unlocks the risk review flow', () => {
    const store = new DemoStore();
    const created = store.createCredit(
      createRequest({ monthlyIncome: 1_200_000 }),
      session('ASESOR_COMERCIAL'),
    );

    const updated = store.addCoDebtor(created.id, coDebtorRequest(), session('ASESOR_COMERCIAL'));

    expect(updated.status).toBe('UNDER_RISK_REVIEW');
    expect(updated.financialDecision).toBe('PASS');
    expect(updated.coDebtor?.fullName).toBe('Codeudor Demo');
    expect(updated.paymentToIncomeRatio).not.toBeNull();
    expect(updated.debtToIncomeRatio).not.toBeNull();
  });

  it('requires the co-debtor consent and the creator of the request', () => {
    const store = new DemoStore();
    const created = store.createCredit(
      createRequest({ monthlyIncome: 1_200_000 }),
      session('ASESOR_COMERCIAL'),
    );

    expect(() =>
      store.addCoDebtor(
        created.id,
        coDebtorRequest({ consent: false }),
        session('ASESOR_COMERCIAL'),
      ),
    ).toThrow(/autorizar/);
    expect(() =>
      store.addCoDebtor(
        created.id,
        coDebtorRequest(),
        session('ASESOR_COMERCIAL', 'BOG-01', 'demo.otro_asesor'),
      ),
    ).toThrow(/creó la solicitud/);
  });

  it('rejects the request when the co-debtor does not close the income gap', () => {
    const store = new DemoStore();
    const created = store.createCredit(
      createRequest({ monthlyIncome: 800_000 }),
      session('ASESOR_COMERCIAL'),
    );

    const updated = store.addCoDebtor(
      created.id,
      coDebtorRequest({ monthlyIncome: 800_000 }),
      session('ASESOR_COMERCIAL'),
    );

    expect(updated.status).toBe('REJECTED');
    expect(updated.financialDecision).toBe('FAILED');
  });

  it('routes PEP applicants to compliance review instead of rejecting them', () => {
    const store = new DemoStore();
    const created = store.createCredit(createRequest({ pep: true }), session('ASESOR_COMERCIAL'));

    expect(created.status).toBe('UNDER_COMPLIANCE_REVIEW');
    expect(created.financialDecision).toBe('PASS');
    expect(created.complianceRequired).toBe(true);
    expect(created.complianceStatus).toBe('PENDING');
  });

  it('records the compliance decision and only the compliance officer can issue it', () => {
    const store = new DemoStore();
    const created = store.createCredit(
      createRequest({ foreignTaxResident: true }),
      session('ASESOR_COMERCIAL'),
    );

    expect(() =>
      store.reviewCompliance(
        created.id,
        { decision: 'APPROVED', notes: null },
        session('GERENTE_RIESGO'),
      ),
    ).toThrow(/oficial de cumplimiento/);
    expect(() =>
      store.reviewCompliance(
        created.id,
        { decision: 'REJECTED', notes: '  ' },
        session('OFICIAL_CUMPLIMIENTO'),
      ),
    ).toThrow(/motivo/);

    const approved = store.reviewCompliance(
      created.id,
      { decision: 'APPROVED', notes: 'Sin hallazgos' },
      session('OFICIAL_CUMPLIMIENTO'),
    );
    expect(approved.status).toBe('UNDER_RISK_REVIEW');
    expect(approved.complianceStatus).toBe('APPROVED');
    expect(approved.complianceReviewedBy).toBe('demo.oficial_cumplimiento');
    expect(approved.complianceReviewedAt).not.toBeNull();
  });

  it('rejects the request when compliance rejects the applicant', () => {
    const store = new DemoStore();
    const created = store.createCredit(createRequest({ pep: true }), session('ASESOR_COMERCIAL'));

    const rejected = store.reviewCompliance(
      created.id,
      { decision: 'REJECTED', notes: 'PEP no justificado' },
      session('OFICIAL_CUMPLIMIENTO'),
    );

    expect(rejected.status).toBe('REJECTED');
    expect(rejected.complianceStatus).toBe('REJECTED');
    expect(rejected.complianceNotes).toBe('PEP no justificado');
  });
});
