import {
  AmortizationMethod,
  ComplianceStatus,
  CreditStatus,
  FinancialDecision,
  RiskLevel,
  Role,
} from './models/models';

export const ROLE_LABELS: Record<Role, string> = {
  CAJERO: 'Cajero',
  ASESOR_COMERCIAL: 'Asesor comercial',
  ANALISTA_CREDITO: 'Analista de crédito',
  ANALISTA_RIESGOS: 'Analista de riesgos',
  SUBGERENTE_SUCURSAL: 'Subgerente de sucursal',
  GERENTE_SUCURSAL: 'Gerente de sucursal',
  DIRECTOR_SUCURSAL: 'Director de sucursal',
  GERENTE_RIESGO: 'Gerente de riesgo',
  AUDITOR: 'Auditor',
  OFICIAL_CUMPLIMIENTO: 'Oficial de cumplimiento',
  ADMINISTRADOR_RRHH: 'Administrador de recursos humanos',
};

export const CREDIT_STATUS_LABELS: Record<CreditStatus, string> = {
  PENDING_RISK: 'Pendiente de riesgo',
  CREATED: 'Creada',
  UNDER_RISK_REVIEW: 'En revisión de riesgo',
  APPROVED: 'Aprobada',
  REJECTED: 'Rechazada',
  DISBURSED: 'Desembolsada',
  PENDING_CO_DEBTOR: 'Pendiente de codeudor',
  UNDER_COMPLIANCE_REVIEW: 'En revisión de cumplimiento',
  RETURNED_FOR_CORRECTION: 'Devuelta para corrección',
};

export const FINANCIAL_DECISION_LABELS: Record<FinancialDecision, string> = {
  PASS: 'Capacidad viable',
  CO_DEBTOR_REQUIRED: 'Requiere codeudor',
  FAILED: 'Capacidad insuficiente',
};

export const COMPLIANCE_STATUS_LABELS: Record<ComplianceStatus, string> = {
  NOT_REQUIRED: 'No requerida',
  PENDING: 'Pendiente de dictamen',
  APPROVED: 'Aprobada por cumplimiento',
  REJECTED: 'Rechazada por cumplimiento',
};

export const RISK_LEVEL_LABELS: Record<RiskLevel, string> = {
  LOW: 'Bajo',
  MEDIUM: 'Medio',
  HIGH: 'Alto',
};

export const RISK_RESULT_LABELS: Record<string, string> = {
  APPROVED: 'Aprobado por riesgo',
  MANUAL_REVIEW: 'Revisión manual',
  REJECTED: 'Rechazado por riesgo',
  RETURN_FOR_CORRECTION: 'Devuelta para corrección',
};

export const AMORTIZATION_METHOD_LABELS: Record<AmortizationMethod, string> = {
  FRENCH: 'Francés (cuota fija)',
  GERMAN: 'Alemán (capital fijo)',
  AMERICAN: 'Americano (capital al final)',
};

export const REQUIRED_ROLE_LABELS: Record<string, string> = {
  GERENTE_SUCURSAL: 'Gerente de sucursal',
  ANALISTA_RIESGOS: 'Analista de riesgos',
  GERENTE_RIESGO: 'Gerente de riesgo',
};

export const DAY_OF_WEEK_LABELS: Record<number, string> = {
  1: 'Lunes',
  2: 'Martes',
  3: 'Miércoles',
  4: 'Jueves',
  5: 'Viernes',
  6: 'Sábado',
  7: 'Domingo',
};

export const RULE_OPERATOR_LABELS: Record<string, string> = {
  LT: 'menor que',
  LTE: 'menor o igual que',
  GT: 'mayor que',
  GTE: 'mayor o igual que',
  EQ: 'igual a',
  IN: 'está en',
  NOT_IN: 'no está en',
  BETWEEN: 'está entre',
};

export const RULE_STAGE_LABELS: Record<string, string> = {
  ANALYSIS: 'Análisis',
  APPROVAL: 'Aprobación',
  DISBURSEMENT: 'Desembolso',
};

export const RULE_ACTION_LABELS: Record<string, string> = {
  RETURN_FOR_CORRECTION: 'Devolver para corrección',
  MANUAL_REVIEW: 'Enviar a revisión manual',
  BLOCK: 'Bloquear',
  REQUIRE_ROLE: 'Exigir aprobación de un rol',
};

/** Acciones válidas en cada etapa; el backend aplica la misma restricción. */
export const RULE_ACTIONS_BY_STAGE: Record<string, string[]> = {
  ANALYSIS: ['RETURN_FOR_CORRECTION', 'MANUAL_REVIEW'],
  APPROVAL: ['BLOCK', 'REQUIRE_ROLE'],
  DISBURSEMENT: ['BLOCK'],
};

/** Roles que pueden aprobar y, por tanto, exigirse en una regla REQUIRE_ROLE. */
export const RULE_REQUIRED_ROLES = ['GERENTE_SUCURSAL', 'ANALISTA_RIESGOS', 'GERENTE_RIESGO'];

export const VARIABLE_SOURCE_LABELS: Record<string, string> = {
  REQUEST: 'Dato de la solicitud',
  PROVIDER: 'Calculada por el sistema',
  DERIVED: 'Fórmula',
};

export const STAGE_OUTCOME_LABELS: Record<string, string> = {
  PASS: 'Sin restricciones',
  BLOCK: 'Bloqueada',
  REQUIRE_ROLE: 'Requiere rol',
};

export const BUREAU_SOURCE_LABELS: Record<string, string> = {
  SIMULATED: 'SIMULADO',
};
