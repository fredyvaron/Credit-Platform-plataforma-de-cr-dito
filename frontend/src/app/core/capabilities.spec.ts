import {
  approvalNeedsOverrideReason,
  can,
  canApprove,
  canAuditPolicies,
  canDisburse,
  canManageCoDebtor,
  canReject,
  canResubmitRisk,
  canRetryRisk,
  hasRiskEvaluationDetail,
  homePath,
  canReviewCreditCompliance,
  canTestRules,
  canWritePolicies,
} from './capabilities';
import { Credit, Role, Session } from './models/models';

function session(role: Role, officeCode = 'BOG-01', demo = false): Session {
  return {
    username: `demo.${role.toLowerCase()}`,
    role,
    officeCode,
    token: demo ? null : 'jwt',
    demo,
  };
}

function credit(overrides: Partial<Credit> = {}): Credit {
  return {
    id: 1,
    clientId: 1,
    requestedAmount: 8_500_000,
    termMonths: 36,
    status: 'UNDER_RISK_REVIEW',
    createdBy: 'demo.asesor_comercial',
    riskScore: 55,
    riskResult: 'MANUAL_REVIEW',
    clientRiskLevel: 'HIGH',
    riskEvaluationId: 1,
    officeId: 1,
    officeCode: 'BOG-01',
    officeRiskLevel: 'LOW',
    requiredApprovalRole: 'GERENTE_SUCURSAL',
    approvalOfficeScoped: true,
    approvedBy: null,
    approvalReason: null,
    overrideApplied: false,
    approvedAt: null,
    rejectedBy: null,
    rejectedAt: null,
    rejectionReason: null,
    amortizationMethod: null,
    annualInterestRate: null,
    totalInterest: null,
    totalPayable: null,
    firstDueDate: null,
    finalDueDate: null,
    planFrozenAt: null,
    monthlyIncome: 4_000_000,
    otherMonthlyObligations: 0,
    incomeProofReference: 'soporte/ingreso.pdf',
    applicantPep: false,
    applicantForeignTaxResident: false,
    coDebtor: null,
    monthlyPayment: 250_000,
    paymentToIncomeRatio: 6.25,
    debtToIncomeRatio: 6.25,
    financialDecision: 'PASS',
    financialEvaluationReason: 'Capacidad de pago viable',
    policyMinimumMonthlyIncome: 2_000_000,
    policyMaxPaymentToIncomeRatio: 30,
    policyMaxDebtToIncomeRatio: 35,
    policyRequireCodebtorBelowMinimumIncome: true,
    complianceRequired: false,
    complianceStatus: 'NOT_REQUIRED',
    complianceReviewedBy: null,
    complianceReviewedAt: null,
    complianceNotes: null,
    installments: [],
    disbursedBy: null,
    disbursedAt: null,
    disbursementBankName: null,
    disbursementAccountType: null,
    maskedDisbursementAccountNumber: null,
    disbursementReference: null,
    netDisbursementAmount: null,
    ...overrides,
  };
}

describe('capabilities', () => {
  it('enforces the required role and office for approval', () => {
    const item = credit();
    expect(canApprove(item, session('GERENTE_SUCURSAL'))).toBe(true);
    expect(canApprove(item, session('GERENTE_SUCURSAL', 'MED-01'))).toBe(false);
    expect(canApprove(item, session('ANALISTA_RIESGOS'))).toBe(false);
    expect(
      canApprove(credit({ requiredApprovalRole: 'ANALISTA_RIESGOS' }), session('ANALISTA_RIESGOS')),
    ).toBe(true);
    expect(canApprove(credit({ status: 'APPROVED' }), session('GERENTE_SUCURSAL'))).toBe(false);
  });

  it('requires an audited reason for a risk-manager override', () => {
    const item = credit();
    const riskManager = session('GERENTE_RIESGO');
    expect(canApprove(item, riskManager)).toBe(true);
    expect(approvalNeedsOverrideReason(item, riskManager)).toBe(true);
    expect(approvalNeedsOverrideReason(item, session('GERENTE_SUCURSAL'))).toBe(false);
    expect(
      approvalNeedsOverrideReason(credit({ requiredApprovalRole: 'GERENTE_RIESGO' }), riskManager),
    ).toBe(false);
  });

  it('limits risk retries to the creator when the role is ASESOR_COMERCIAL', () => {
    const pending = credit({ status: 'PENDING_RISK' });
    const adviser = session('ASESOR_COMERCIAL');
    expect(canRetryRisk(pending, adviser)).toBe(true);
    expect(canRetryRisk({ ...pending, createdBy: 'demo.otro_asesor' }, adviser)).toBe(false);
    expect(canRetryRisk(pending, session('ANALISTA_RIESGOS'))).toBe(true);
  });

  it('lets only the creating adviser resubmit a credit returned for correction', () => {
    const returned = credit({ status: 'RETURNED_FOR_CORRECTION' });
    const adviser = session('ASESOR_COMERCIAL');
    expect(canResubmitRisk({ ...returned, createdBy: adviser.username }, adviser)).toBe(true);
    expect(canResubmitRisk({ ...returned, createdBy: 'demo.otro_asesor' }, adviser)).toBe(false);
    expect(canResubmitRisk({ ...returned, createdBy: 'demo.gerente_riesgo' }, session('GERENTE_RIESGO'))).toBe(
      false,
    );
    expect(canResubmitRisk({ ...credit(), createdBy: adviser.username }, adviser)).toBe(false);
  });

  it('shows the evaluation detail once risks answered or the credit was returned', () => {
    expect(hasRiskEvaluationDetail(credit({ riskEvaluationId: 5 }))).toBe(true);
    expect(hasRiskEvaluationDetail(credit({ riskEvaluationId: null, status: 'PENDING_RISK' }))).toBe(false);
    expect(
      hasRiskEvaluationDetail(credit({ riskEvaluationId: null, status: 'RETURNED_FOR_CORRECTION' })),
    ).toBe(true);
  });

  it('limits identity correction to the risk manager and its history to manager and auditor', () => {
    expect(can('GERENTE_RIESGO', 'clients:identityWrite')).toBe(true);
    expect(can('AUDITOR', 'clients:identityWrite')).toBe(false);
    expect(can('ASESOR_COMERCIAL', 'clients:identityWrite')).toBe(false);
    expect(can('AUDITOR', 'clients:identityAuditRead')).toBe(true);
    expect(can('ASESOR_COMERCIAL', 'clients:identityAuditRead')).toBe(false);
  });

  it('separates policy writing from policy reading and auditing', () => {
    expect(canWritePolicies(session('GERENTE_RIESGO', 'BOG-01', true))).toBe(true);
    expect(canWritePolicies(session('GERENTE_RIESGO'))).toBe(true);
    expect(canWritePolicies(session('ANALISTA_RIESGOS'))).toBe(false);
    expect(canWritePolicies(session('GERENTE_SUCURSAL', 'BOG-01', true))).toBe(false);
    expect(canTestRules(session('GERENTE_RIESGO'))).toBe(true);
    expect(canTestRules(session('ANALISTA_RIESGOS'))).toBe(true);
    expect(canTestRules(session('AUDITOR'))).toBe(false);
    expect(can('GERENTE_RIESGO', 'policies:read')).toBe(true);
    expect(can('ANALISTA_RIESGOS', 'policies:read')).toBe(true);
    expect(can('AUDITOR', 'policies:read')).toBe(true);
    expect(can('ASESOR_COMERCIAL', 'policies:read')).toBe(false);
    expect(canAuditPolicies(session('GERENTE_RIESGO'))).toBe(true);
    expect(canAuditPolicies(session('AUDITOR'))).toBe(true);
    expect(canAuditPolicies(session('ANALISTA_RIESGOS'))).toBe(false);
    expect(canAuditPolicies(session('ASESOR_COMERCIAL'))).toBe(false);
  });

  it('checks status and role for disbursement and generic capabilities', () => {
    expect(canDisburse(credit({ status: 'APPROVED' }), session('CAJERO'))).toBe(true);
    expect(canDisburse(credit({ status: 'REJECTED' }), session('CAJERO'))).toBe(false);
    expect(can(session('ANALISTA_CREDITO').role, 'risks:create')).toBe(false);
    expect(can('ANALISTA_RIESGOS', 'risks:create')).toBe(true);
    expect(can(null, 'credits:create')).toBe(false);
  });

  it('limits risk evaluation reading to the roles allowed by risks-service', () => {
    expect(can('ANALISTA_RIESGOS', 'risks:read')).toBe(true);
    expect(can('GERENTE_RIESGO', 'risks:read')).toBe(true);
    expect(can('AUDITOR', 'risks:read')).toBe(true);
    expect(can('ASESOR_COMERCIAL', 'risks:read')).toBe(false);
    expect(can('CAJERO', 'risks:read')).toBe(false);
    expect(can('GERENTE_SUCURSAL', 'risks:read')).toBe(false);
  });

  it('limits organization profile editing to risk and branch managers', () => {
    expect(can('GERENTE_RIESGO', 'organization:write')).toBe(true);
    expect(can('GERENTE_SUCURSAL', 'organization:write')).toBe(true);
    expect(can('ANALISTA_RIESGOS', 'organization:write')).toBe(false);
    expect(can(null, 'organization:write')).toBe(false);
  });

  it('separates client contact, segment and employee administration permissions', () => {
    expect(can('ASESOR_COMERCIAL', 'clients:create')).toBe(true);
    expect(can('ASESOR_COMERCIAL', 'clients:contactWrite')).toBe(true);
    expect(can('ASESOR_COMERCIAL', 'clients:segmentWrite')).toBe(false);
    expect(can('GERENTE_RIESGO', 'clients:segmentWrite')).toBe(true);
    expect(can('GERENTE_RIESGO', 'clients:segmentAuditRead')).toBe(true);
    expect(can('AUDITOR', 'clients:segmentAuditRead')).toBe(true);
    expect(can('AUDITOR', 'clients:segmentWrite')).toBe(false);
    expect(can('ADMINISTRADOR_RRHH', 'employees:manage')).toBe(true);
    expect(can('ADMINISTRADOR_RRHH', 'clients:contactWrite')).toBe(false);
    expect(can('ASESOR_COMERCIAL', 'employees:manage')).toBe(false);
  });

  it('keeps human resources away from clients and credits and sends them to employees', () => {
    expect(can('ADMINISTRADOR_RRHH', 'credits:read')).toBe(false);
    expect(can('ADMINISTRADOR_RRHH', 'clients:read')).toBe(false);
    expect(can('ADMINISTRADOR_RRHH', 'employees:read')).toBe(true);
    expect(can('ADMINISTRADOR_RRHH', 'offices:read')).toBe(true);
    expect(homePath('ADMINISTRADOR_RRHH')).toBe('/employees');
    expect(homePath('AUDITOR')).toBe('/credits');
    expect(homePath('CAJERO')).toBe('/credits');
  });

  it('limits rejection of approved credits to the risk manager', () => {
    const approved = credit({ status: 'APPROVED' });
    expect(canReject(approved, session('GERENTE_RIESGO'))).toBe(true);
    expect(canReject(approved, session('ANALISTA_CREDITO'))).toBe(false);
    expect(canReject(credit({ status: 'UNDER_RISK_REVIEW' }), session('ANALISTA_CREDITO'))).toBe(
      true,
    );
  });

  it('blocks approval when the financial decision is not favorable', () => {
    expect(
      canApprove(credit({ financialDecision: 'CO_DEBTOR_REQUIRED' }), session('GERENTE_SUCURSAL')),
    ).toBe(false);
    expect(canApprove(credit({ financialDecision: 'FAILED' }), session('GERENTE_SUCURSAL'))).toBe(
      false,
    );
  });

  it('blocks approval while the compliance review is pending', () => {
    const pending = credit({
      complianceRequired: true,
      complianceStatus: 'PENDING',
      status: 'UNDER_COMPLIANCE_REVIEW',
    });
    expect(canApprove(pending, session('GERENTE_SUCURSAL'))).toBe(false);
    expect(
      canApprove(
        credit({ complianceRequired: true, complianceStatus: 'APPROVED' }),
        session('GERENTE_SUCURSAL'),
      ),
    ).toBe(true);
  });

  it('allows registering a co-debtor only in the pending state and by the creator', () => {
    const pending = credit({ status: 'PENDING_CO_DEBTOR' });
    const adviser = session('ASESOR_COMERCIAL');
    expect(canManageCoDebtor(pending, adviser)).toBe(true);
    expect(canManageCoDebtor({ ...pending, createdBy: 'demo.otro_asesor' }, adviser)).toBe(false);
    expect(canManageCoDebtor(pending, session('ANALISTA_CREDITO'))).toBe(true);
    expect(canManageCoDebtor(credit(), session('ANALISTA_CREDITO'))).toBe(false);
    expect(canManageCoDebtor(pending, session('OFICIAL_CUMPLIMIENTO'))).toBe(false);
  });

  it('allows compliance review only to the compliance officer while it is pending', () => {
    const pending = credit({
      status: 'UNDER_COMPLIANCE_REVIEW',
      complianceRequired: true,
      complianceStatus: 'PENDING',
    });
    expect(canReviewCreditCompliance(pending, session('OFICIAL_CUMPLIMIENTO'))).toBe(true);
    expect(canReviewCreditCompliance(pending, session('GERENTE_RIESGO'))).toBe(false);
    expect(
      canReviewCreditCompliance(
        credit({ ...pending, complianceStatus: 'APPROVED' }),
        session('OFICIAL_CUMPLIMIENTO'),
      ),
    ).toBe(false);
  });
});
