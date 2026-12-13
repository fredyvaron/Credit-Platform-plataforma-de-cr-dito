import { Credit, Role, Session } from './models/models';

export type Capability =
  | 'clients:read'
  | 'offices:read'
  | 'employees:read'
  | 'credits:read'
  | 'clients:create'
  | 'clients:contactWrite'
  | 'clients:segmentWrite'
  | 'clients:segmentAuditRead'
  | 'clients:identityWrite'
  | 'clients:officeWrite'
  | 'clients:identityAuditRead'
  | 'credits:resubmitRisk'
  | 'employees:manage'
  | 'credits:create'
  | 'credits:retryRisk'
  | 'credits:approve'
  | 'credits:reject'
  | 'credits:disburse'
  | 'credits:coDebtor'
  | 'risks:read'
  | 'risks:create'
  | 'risks:testRules'
  | 'policies:read'
  | 'credits:complianceReview'
  | 'policies:write'
  | 'policies:audit'
  | 'organization:write';

const ALL_READ = [
  'clients:read',
  'offices:read',
  'employees:read',
  'credits:read',
] as const;

const CAPABILITIES: Record<Role, ReadonlySet<string>> = {
  CAJERO: new Set([...ALL_READ, 'credits:disburse']),
  ASESOR_COMERCIAL: new Set([
    ...ALL_READ,
    'clients:create',
    'clients:contactWrite',
    'credits:create',
    'credits:retryRisk',
    'credits:resubmitRisk',
    'credits:coDebtor',
  ]),
  ANALISTA_CREDITO: new Set([
    ...ALL_READ,
    'credits:reject',
    'credits:disburse',
    'credits:coDebtor',
  ]),
  ANALISTA_RIESGOS: new Set([
    ...ALL_READ,
    'policies:read',
    'credits:retryRisk',
    'credits:approve',
    'risks:read',
    'risks:create',
    'risks:testRules',
  ]),
  SUBGERENTE_SUCURSAL: new Set([...ALL_READ, 'credits:reject', 'credits:disburse']),
  GERENTE_SUCURSAL: new Set([
    ...ALL_READ,
    'credits:retryRisk',
    'credits:approve',
    'credits:reject',
    'credits:disburse',
    'organization:write',
  ]),
  DIRECTOR_SUCURSAL: new Set([...ALL_READ, 'credits:reject', 'credits:disburse']),
  GERENTE_RIESGO: new Set([
    ...ALL_READ,
    'risks:read',
    'risks:testRules',
    'clients:segmentWrite',
    'clients:segmentAuditRead',
    'clients:identityWrite',
    'clients:identityAuditRead',
    'clients:officeWrite',
    'policies:read',
    'credits:retryRisk',
    'credits:approve',
    'credits:reject',
    'policies:write',
    'policies:audit',
    'organization:write',
  ]),
  AUDITOR: new Set([...ALL_READ, 'risks:read', 'policies:read', 'policies:audit', 'clients:segmentAuditRead', 'clients:identityAuditRead']),
  OFICIAL_CUMPLIMIENTO: new Set([...ALL_READ, 'credits:complianceReview']),
  // Recursos Humanos no consulta clientes ni solicitudes: el backend también lo rechaza (403).
  ADMINISTRADOR_RRHH: new Set(['offices:read', 'employees:read', 'employees:manage']),
};

/** Página inicial según el rol: quien no ve solicitudes entra a Empleados. */
export function homePath(role: Role | null | undefined): string {
  return can(role, 'credits:read') ? '/credits' : '/employees';
}

/** Mismos roles nacionales que OfficeAccess en credits-service: ven y operan todas las oficinas. */
const ALL_OFFICES_ROLES: ReadonlySet<Role> = new Set<Role>([
  'GERENTE_RIESGO',
  'ANALISTA_RIESGOS',
  'ANALISTA_CREDITO',
  'OFICIAL_CUMPLIMIENTO',
  'AUDITOR',
]);

export function seesAllOffices(role: Role | null | undefined): boolean {
  return role ? ALL_OFFICES_ROLES.has(role) : false;
}

export function can(role: Role | null | undefined, capability: Capability): boolean {
  return role ? CAPABILITIES[role].has(capability) : false;
}

export function canRetryRisk(credit: Credit, session: Session): boolean {
  if (credit.status !== 'PENDING_RISK' || !can(session.role, 'credits:retryRisk')) {
    return false;
  }
  return session.role !== 'ASESOR_COMERCIAL' || credit.createdBy === session.username;
}

/** Solo el asesor que creó la solicitud corrige y reenvía tras una devolución por reglas. */
export function canResubmitRisk(credit: Credit, session: Session): boolean {
  return (
    credit.status === 'RETURNED_FOR_CORRECTION' &&
    can(session.role, 'credits:resubmitRisk') &&
    credit.createdBy === session.username
  );
}

/** Hay detalle de evaluación automática cuando risks ya respondió al menos una vez. */
export function hasRiskEvaluationDetail(credit: Credit): boolean {
  return credit.riskEvaluationId !== null || credit.status === 'RETURNED_FOR_CORRECTION';
}

export function canApprove(credit: Credit, session: Session): boolean {
  if (
    credit.status !== 'UNDER_RISK_REVIEW' ||
    !can(session.role, 'credits:approve') ||
    !credit.requiredApprovalRole ||
    credit.financialDecision !== 'PASS' ||
    (credit.complianceRequired && credit.complianceStatus !== 'APPROVED')
  ) {
    return false;
  }
  if (session.role === 'GERENTE_RIESGO') {
    return true;
  }
  if (credit.requiredApprovalRole !== session.role) {
    return false;
  }
  return !credit.approvalOfficeScoped || credit.officeCode === session.officeCode;
}

export function canDisburse(credit: Credit, session: Session): boolean {
  return credit.status === 'APPROVED' && can(session.role, 'credits:disburse');
}

/** Probar reglas con datos de ejemplo (gerente y analista de riesgos). */
export function canTestRules(session: Session): boolean {
  return can(session.role, 'risks:testRules');
}

export function canWritePolicies(session: Session): boolean {
  return can(session.role, 'policies:write');
}

export function canAuditPolicies(session: Session): boolean {
  return can(session.role, 'policies:audit');
}

export function canReviewCreditCompliance(credit: Credit, session: Session): boolean {
  return (
    credit.status === 'UNDER_COMPLIANCE_REVIEW' &&
    credit.complianceStatus === 'PENDING' &&
    can(session.role, 'credits:complianceReview')
  );
}

export function canEvaluateRisk(credit: Credit): boolean {
  return credit.status === 'PENDING_RISK';
}

export function getCreditStage(
  status: string,
): 'pending_risk' | 'under_risk_review' | 'approved' | 'disbursed' | 'rejected' {
  switch (status) {
    case 'PENDING_RISK':
      return 'pending_risk';
    case 'UNDER_RISK_REVIEW':
      return 'under_risk_review';
    case 'APPROVED':
      return 'approved';
    case 'DISBURSED':
      return 'disbursed';
    case 'REJECTED':
      return 'rejected';
    default:
      return 'pending_risk';
  }
}

export function canReject(credit: Credit, session: Session): boolean {
  return (
    credit.status !== 'DISBURSED' &&
    credit.status !== 'REJECTED' &&
    can(session.role, 'credits:reject') &&
    (credit.status !== 'APPROVED' || session.role === 'GERENTE_RIESGO')
  );
}

export function approvalNeedsOverrideReason(credit: Credit, session: Session): boolean {
  return (
    session.role === 'GERENTE_RIESGO' &&
    (credit.requiredApprovalRole !== session.role ||
      (credit.approvalOfficeScoped && credit.officeCode !== session.officeCode))
  );
}

export function canManageCoDebtor(credit: Credit, session: Session): boolean {
  if (credit.status !== 'PENDING_CO_DEBTOR' || !can(session.role, 'credits:coDebtor')) {
    return false;
  }
  return session.role !== 'ASESOR_COMERCIAL' || credit.createdBy === session.username;
}
