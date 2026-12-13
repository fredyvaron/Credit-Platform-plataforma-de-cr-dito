export const ROLES = [
  'CAJERO',
  'ASESOR_COMERCIAL',
  'ANALISTA_CREDITO',
  'ANALISTA_RIESGOS',
  'SUBGERENTE_SUCURSAL',
  'GERENTE_SUCURSAL',
  'DIRECTOR_SUCURSAL',
  'GERENTE_RIESGO',
  'AUDITOR',
  'OFICIAL_CUMPLIMIENTO',
  'ADMINISTRADOR_RRHH',
] as const;

export type Role = (typeof ROLES)[number];
export type ClientSegment = 'STANDARD' | 'PREMIUM' | 'VIP';
export type RiskLevel = 'LOW' | 'MEDIUM' | 'HIGH';
export type AmortizationMethod = 'FRENCH' | 'GERMAN' | 'AMERICAN';
export type CreditStatus =
  | 'PENDING_RISK'
  | 'CREATED'
  | 'UNDER_RISK_REVIEW'
  | 'APPROVED'
  | 'REJECTED'
  | 'DISBURSED'
  | 'PENDING_CO_DEBTOR'
  | 'UNDER_COMPLIANCE_REVIEW'
  | 'RETURNED_FOR_CORRECTION';
export type FinancialDecision = 'PASS' | 'CO_DEBTOR_REQUIRED' | 'FAILED';
export type ComplianceStatus = 'NOT_REQUIRED' | 'PENDING' | 'APPROVED' | 'REJECTED';

export interface AppConfig {
  apiBaseUrl: string;
  demoAvailable: boolean;
}

export interface LoginResponse {
  token: string;
  role: string;
  officeCode: string | null;
}

export interface Session {
  username: string;
  role: Role;
  officeCode: string | null;
  token: string | null;
  demo: boolean;
}

export interface Office {
  id: number;
  code: string;
  name: string;
  address: string;
  phone: string;
  municipality: string;
  department: string;
  daneCode: string;
  managerName: string;
  riskLevel: RiskLevel;
}

export interface Client {
  id: number;
  documentNumber: string;
  fullName: string;
  email: string;
  phone: string;
  segment: string;
  officeId: number;
  birthDate: string | null;
  clientType: ClientType;
}

export type ClientType = 'PERSONA_NATURAL' | 'PERSONA_JURIDICA';

export interface ClientRequest {
  documentNumber: string;
  fullName: string;
  email: string;
  phone: string;
  officeId: number;
  birthDate: string | null;
  clientType: ClientType;
}

export interface ClientContactRequest {
  email: string;
  phone: string;
}

export interface ClientSegmentRequest {
  segment: ClientSegment;
  reason: string;
}

export interface ClientSegmentAuditEvent {
  id: number;
  clientId: number;
  previousSegment: string;
  newSegment: ClientSegment;
  changedBy: string;
  reason: string;
  changedAt: string;
}

export interface Employee {
  id: number;
  documentNumber: string;
  fullName: string;
  role: Role;
  branchName: string;
  officeId: number;
  active: boolean;
  deactivatedBy: string | null;
  deactivatedAt: string | null;
}

export interface EmployeeRequest {
  documentNumber: string;
  fullName: string;
  role: Role;
  branchName: string;
  officeId: number;
}

export interface ApprovalRule {
  id: number;
  minAmount: number;
  maxAmount: number | null;
  officeCode: string | null;
  officeRiskLevel: RiskLevel | null;
  clientRiskLevel: RiskLevel | null;
  requiredRole: 'GERENTE_SUCURSAL' | 'ANALISTA_RIESGOS' | 'GERENTE_RIESGO';
  officeScoped: boolean;
  priority: number;
  active: boolean;
}

export interface Policy {
  id: number;
  policyName: string;
  minScore: number;
  maxAmountAutoApprove: number;
  lowRiskMinScore: number | null;
  mediumRiskMinScore: number | null;
  defaultAmortizationMethod: AmortizationMethod;
  lowRiskAnnualRate: number;
  mediumRiskAnnualRate: number;
  highRiskAnnualRate: number;
  minimumMonthlyIncome: number;
  maxPaymentToIncomeRatio: number;
  maxDebtToIncomeRatio: number;
  requireCodebtorBelowMinimumIncome: boolean;
  revision: number;
  createdBy: string | null;
  updatedBy: string | null;
  updatedAt: string;
  changeReason: string | null;
  approvalRules: ApprovalRule[];
  rules?: PolicyRule[];
}

export type RuleOperator = 'LT' | 'LTE' | 'GT' | 'GTE' | 'EQ' | 'IN' | 'NOT_IN' | 'BETWEEN';
export type RuleStage = 'ANALYSIS' | 'APPROVAL' | 'DISBURSEMENT';
export type RuleAction = 'RETURN_FOR_CORRECTION' | 'MANUAL_REVIEW' | 'BLOCK' | 'REQUIRE_ROLE';
export type VariableSource = 'REQUEST' | 'PROVIDER' | 'DERIVED';

export interface PolicyRuleCondition {
  variableCode: string;
  operator: RuleOperator;
  literalValue: string | null;
  referenceCode: 'MINIMUM_WAGE_BASE' | null;
  multiplier: number | null;
  /** Condiciones del mismo grupo se combinan con Y; los grupos, con O. */
  groupIndex?: number;
  /** Umbral = otra variable × multiplicador (opcional). */
  compareVariableCode?: string | null;
}

export interface PolicyRule {
  code: string;
  name: string;
  message: string;
  action: RuleAction;
  conditions: PolicyRuleCondition[];
  stage?: RuleStage;
  requiredRole?: string | null;
}

export interface PolicyVariable {
  code: string;
  label: string;
  dataType: 'NUMBER' | 'TEXT';
  sourceType: VariableSource;
  expression: string | null;
  stages: RuleStage[];
  status: 'ACTIVE' | 'INACTIVE';
  description: string | null;
  updatedBy: string | null;
  updatedAt: string | null;
}

export interface PolicyVariableRequest {
  code: string;
  label: string;
  expression: string | null;
  stages: RuleStage[];
  description: string | null;
  status: 'ACTIVE' | 'INACTIVE';
  changeReason: string;
}

export interface StageEvaluationCondition {
  ruleCode: string;
  ruleName: string;
  ruleMessage: string;
  action: RuleAction;
  requiredRole: string | null;
  variableCode: string;
  variableLabel: string;
  operator: RuleOperator;
  threshold: string;
  actualValue: string | null;
  compareVariableCode: string | null;
}

export interface StageEvaluation {
  id: number;
  creditRequestId: number;
  stage: 'APPROVAL' | 'DISBURSEMENT';
  outcome: 'PASS' | 'BLOCK' | 'REQUIRE_ROLE';
  requiredRoles: string[];
  policyId: number | null;
  policyRevision: number | null;
  riskGroup: string | null;
  bureauScore: number | null;
  requestedBy: string;
  requestedRole: string;
  evaluatedAt: string;
  firedConditions: StageEvaluationCondition[];
}

/** Regla ya resuelta (umbral efectivo) que se envía a risks para probarla con datos de ejemplo. */
export interface RuleTestRequest {
  rule: {
    code: string;
    name: string;
    message: string;
    action: RuleAction;
    stage: RuleStage;
    requiredRole: string | null;
    conditions: {
      variableCode: string;
      variableLabel: string;
      dataType: 'NUMBER' | 'TEXT';
      operator: RuleOperator;
      threshold: string | null;
      multiplier: number | null;
      groupIndex: number;
      compareVariableCode: string | null;
    }[];
  };
  derivedVariables: { code: string; label: string; expression: string }[];
  facts: Record<string, string>;
}

export interface RuleTestResponse {
  fired: boolean;
  facts: Record<string, string | null>;
  conditions: {
    groupIndex: number;
    variableCode: string;
    operator: RuleOperator;
    threshold: string | null;
    actualValue: string | null;
    matched: boolean;
  }[];
}

export interface MinimumWage {
  id: number;
  validYear: number;
  status: 'ACTIVE' | 'INACTIVE';
  baseSalary: number;
  salaryWithTransport: number;
  createdBy: string;
  createdAt: string;
  updatedBy: string | null;
  updatedAt: string | null;
}

export interface MinimumWageRequest {
  validYear: number;
  status: 'ACTIVE' | 'INACTIVE';
  baseSalary: number;
  salaryWithTransport: number;
  changeReason: string;
}

export type RiskGroupDecision = 'STANDARD_FLOW' | 'MANUAL_REVIEW' | 'REJECT';

export interface RiskGroup {
  code: string;
  name: string;
  minScore: number;
  maxScore: number;
  riskLevel: RiskLevel;
  decision: RiskGroupDecision;
  status: 'ACTIVE' | 'INACTIVE';
  updatedBy: string | null;
  updatedAt: string | null;
}

export interface RiskGroupsUpdateRequest {
  groups: {
    code: string;
    name: string;
    minScore: number;
    maxScore: number;
    riskLevel: RiskLevel;
    decision: RiskGroupDecision;
  }[];
  changeReason: string;
}

export interface ReferenceAuditEvent {
  id: number;
  action: string;
  actor: string;
  reason: string | null;
  previousValue: string | null;
  newValue: string | null;
  createdAt: string;
}

export interface RiskEvaluationCondition {
  ruleCode: string;
  ruleName: string;
  ruleMessage: string;
  variableCode: string;
  variableLabel: string;
  operator: RuleOperator;
  threshold: string;
  actualValue: string | null;
  referenceCode: string | null;
  referenceYear: number | null;
  multiplier: number | null;
  /** Ausente en evaluaciones anteriores a las etapas: eran devoluciones. */
  action?: RuleAction | null;
  compareVariableCode?: string | null;
}

export interface RiskEvaluationDetail {
  id: number;
  creditRequestId: number;
  score: number;
  result: string;
  riskLevel: string | null;
  policyId: number | null;
  policyRevision: number | null;
  riskGroup: string | null;
  bureauScore: number | null;
  bureauSource: string | null;
  applicantAge: number | null;
  evaluatedAt: string | null;
  failedConditions: RiskEvaluationCondition[];
}

export interface CorrectCreditRequest {
  requestedAmount: number | null;
  termMonths: number | null;
  monthlyIncome: number | null;
  otherMonthlyObligations: number | null;
  incomeProofReference: string | null;
  reason: string;
}

export interface ClientIdentityRequest {
  clientType: ClientType;
  birthDate: string | null;
  reason: string;
}

export interface ClientOfficeAudit {
  id: number;
  previousOfficeId: number | null;
  newOfficeId: number;
  changedBy: string;
  reason: string;
  changedAt: string;
}

export interface ClientIdentityAudit {
  id: number;
  previousValue: string;
  newValue: string;
  changedBy: string;
  reason: string;
  changedAt: string;
}

export interface PolicyRequest {
  policyName: string;
  minScore: number;
  maxAmountAutoApprove: number;
  lowRiskMinScore: number;
  mediumRiskMinScore: number;
  defaultAmortizationMethod: AmortizationMethod;
  lowRiskAnnualRate: number;
  mediumRiskAnnualRate: number;
  highRiskAnnualRate: number;
  minimumMonthlyIncome: number;
  maxPaymentToIncomeRatio: number;
  maxDebtToIncomeRatio: number;
  requireCodebtorBelowMinimumIncome: boolean;
  changeReason: string;
  rules?: PolicyRule[];
  approvalRules: {
    minAmount: number;
    maxAmount: number | null;
    officeCode: string | null;
    officeRiskLevel: RiskLevel | null;
    clientRiskLevel: RiskLevel | null;
    requiredRole: ApprovalRule['requiredRole'];
    officeScoped: boolean;
    priority: number;
    active: boolean;
  }[];
}

export interface PolicyAuditEvent {
  id: number;
  policyId: number;
  action: string;
  actor: string;
  reason: string | null;
  createdAt: string;
}

export interface CreditInstallment {
  installmentNumber: number;
  dueDate: string;
  openingBalance: number;
  principal: number;
  interest: number;
  total: number;
  closingBalance: number;
}

export type CreditDocumentType = 'INCOME_PROOF' | 'CO_DEBTOR_INCOME_PROOF';
export type BankAccountType = 'SAVINGS' | 'CHECKING' | 'OTHER';

export interface CreditDocument {
  id: string;
  type: CreditDocumentType;
  originalFilename: string;
  mediaType: string;
  sizeBytes: number;
  uploadedBy: string;
  uploadedAt: string;
}

export interface DisbursementRequest {
  bankName: string | null;
  accountType: BankAccountType | null;
  accountNumber: string | null;
  transactionReference: string | null;
  netAmount: number | null;
}

export interface CoDebtor {
  fullName: string;
  documentNumber: string;
  monthlyIncome: number;
  otherMonthlyObligations: number;
  incomeProofReference: string;
  consent: boolean;
  pep: boolean;
  foreignTaxResident: boolean;
}

export interface CoDebtorRequest {
  fullName: string;
  documentNumber: string;
  monthlyIncome: number;
  otherMonthlyObligations: number;
  incomeProofReference: string;
  consent: boolean;
  pep: boolean;
  foreignTaxResident: boolean;
}

export interface Credit {
  id: number;
  clientId: number;
  requestedAmount: number;
  termMonths: number;
  status: CreditStatus;
  createdBy: string;
  riskScore: number | null;
  riskResult: string | null;
  clientRiskLevel: RiskLevel | null;
  riskEvaluationId: number | null;
  officeId: number;
  officeCode: string;
  officeRiskLevel: RiskLevel | null;
  requiredApprovalRole: string | null;
  approvalOfficeScoped: boolean;
  approvedBy: string | null;
  approvalReason: string | null;
  overrideApplied: boolean;
  approvedAt: string | null;
  rejectedBy: string | null;
  rejectedAt: string | null;
  rejectionReason: string | null;
  riskAttempt?: number;
  riskReturnReason?: string | null;
  riskGroup?: string | null;
  amortizationMethod: AmortizationMethod | null;
  annualInterestRate: number | null;
  totalInterest: number | null;
  totalPayable: number | null;
  firstDueDate: string | null;
  finalDueDate: string | null;
  planFrozenAt: string | null;
  monthlyIncome: number | null;
  otherMonthlyObligations: number;
  incomeProofReference: string | null;
  applicantPep: boolean;
  applicantForeignTaxResident: boolean;
  coDebtor: CoDebtor | null;
  monthlyPayment: number | null;
  paymentToIncomeRatio: number | null;
  debtToIncomeRatio: number | null;
  financialDecision: FinancialDecision | null;
  financialEvaluationReason: string | null;
  policyMinimumMonthlyIncome: number | null;
  policyMaxPaymentToIncomeRatio: number | null;
  policyMaxDebtToIncomeRatio: number | null;
  policyRequireCodebtorBelowMinimumIncome: boolean;
  complianceRequired: boolean;
  complianceStatus: ComplianceStatus;
  complianceReviewedBy: string | null;
  complianceReviewedAt: string | null;
  complianceNotes: string | null;
  installments: CreditInstallment[];
  disbursedBy: string | null;
  disbursedAt: string | null;
  disbursementBankName: string | null;
  disbursementAccountType: BankAccountType | null;
  maskedDisbursementAccountNumber: string | null;
  disbursementReference: string | null;
  netDisbursementAmount: number | null;
}

export interface CreateCreditRequest {
  clientId: number;
  requestedAmount: number;
  termMonths: number;
  amortizationMethod?: AmortizationMethod | null;
  monthlyIncome: number;
  otherMonthlyObligations: number;
  incomeProofReference: string;
  pep: boolean;
  foreignTaxResident: boolean;
  coDebtor?: CoDebtorRequest | null;
}

export interface OrganizationSchedule {
  dayOfWeek: number;
  openingTime: string;
  closingTime: string;
  active: boolean;
}

export interface OrganizationProfile {
  id: number;
  legalName: string;
  tradeName: string | null;
  nit: string;
  address: string;
  municipality: string;
  department: string;
  phone: string | null;
  email: string | null;
  website: string | null;
  updatedBy: string | null;
  updatedAt: string | null;
  schedules: OrganizationSchedule[];
}

export interface OrganizationProfileRequest {
  legalName: string;
  tradeName: string | null;
  nit: string;
  address: string;
  municipality: string;
  department: string;
  phone: string | null;
  email: string | null;
  website: string | null;
  schedules: OrganizationSchedule[];
}

export interface ComplianceReviewRequest {
  decision: 'APPROVED' | 'REJECTED';
  notes: string | null;
}

export interface RiskEvaluation {
  id: number;
  creditRequestId: number;
  /** Puntaje manual heredado (0-100): solo evaluaciones manuales antiguas. Las nuevas registran motivo. */
  score: number | null;
  /** Motivo de la decisión manual del analista. */
  manualReason?: string | null;
  riskGroup?: string | null;
  bureauScore?: number | null;
  bureauSource?: string | null;
  result: 'APPROVED' | 'MANUAL_REVIEW' | 'REJECTED';
  riskLevel: RiskLevel | null;
  policyId: number | null;
  policyMinScore: number | null;
  policyMaxAmountAutoApprove: number | null;
}

export interface ManualRiskRequest {
  creditRequestId: number;
  result: 'APPROVED' | 'MANUAL_REVIEW' | 'REJECTED';
  /** Obligatorio: entre 10 y 500 caracteres. */
  reason: string;
}
