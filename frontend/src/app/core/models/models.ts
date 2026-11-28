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
  | 'UNDER_COMPLIANCE_REVIEW';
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
}

export interface ClientRequest {
  documentNumber: string;
  fullName: string;
  email: string;
  phone: string;
  officeId: number;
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
  score: number;
  result: 'APPROVED' | 'MANUAL_REVIEW' | 'REJECTED';
  riskLevel: RiskLevel | null;
  policyId: number | null;
  policyMinScore: number | null;
  policyMaxAmountAutoApprove: number | null;
}

export interface ManualRiskRequest {
  creditRequestId: number;
  score: number;
  result: 'APPROVED' | 'MANUAL_REVIEW' | 'REJECTED';
  analystName: string;
}
