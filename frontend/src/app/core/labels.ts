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
