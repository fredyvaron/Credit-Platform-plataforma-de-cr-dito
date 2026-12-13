import {
  Client,
  Credit,
  Employee,
  Office,
  OrganizationProfile,
  Policy,
  RiskEvaluation,
} from '../models/models';
import { annualRateForRisk, calculateFinancialPlan } from '../finance';

export interface DemoData {
  offices: Office[];
  clients: Client[];
  employees: Employee[];
  policies: Policy[];
  organizationProfile: OrganizationProfile;
  credits: Credit[];
  riskEvaluations: RiskEvaluation[];
}

type FinancialFields = Pick<
  Credit,
  | 'monthlyIncome'
  | 'otherMonthlyObligations'
  | 'incomeProofReference'
  | 'applicantPep'
  | 'applicantForeignTaxResident'
  | 'coDebtor'
  | 'monthlyPayment'
  | 'paymentToIncomeRatio'
  | 'debtToIncomeRatio'
  | 'financialDecision'
  | 'financialEvaluationReason'
  | 'policyMinimumMonthlyIncome'
  | 'policyMaxPaymentToIncomeRatio'
  | 'policyMaxDebtToIncomeRatio'
  | 'policyRequireCodebtorBelowMinimumIncome'
  | 'complianceRequired'
  | 'complianceStatus'
  | 'complianceReviewedBy'
  | 'complianceReviewedAt'
  | 'complianceNotes'
>;

type CreditSeed = Omit<
  Credit,
  | keyof FinancialFields
  | 'rejectedBy'
  | 'rejectedAt'
  | 'rejectionReason'
  | 'disbursedBy'
  | 'disbursedAt'
  | 'disbursementBankName'
  | 'disbursementAccountType'
  | 'maskedDisbursementAccountNumber'
  | 'disbursementReference'
  | 'netDisbursementAmount'
>;

export function createDemoData(): DemoData {
  const data: Omit<DemoData, 'credits'> & { credits: CreditSeed[] } = {
    offices: [
      {
        id: 1,
        code: 'BOG-01',
        name: 'Sucursal Bogotá Centro',
        address: 'Calle 26 # 13-45',
        phone: '6015550101',
        municipality: 'Bogotá D.C.',
        department: 'Cundinamarca',
        daneCode: '11001',
        managerName: 'Laura Méndez',
        riskLevel: 'LOW',
      },
      {
        id: 2,
        code: 'MED-01',
        name: 'Sucursal Medellín',
        address: 'Carrera 43A # 1-50',
        phone: '6045550202',
        municipality: 'Medellín',
        department: 'Antioquia',
        daneCode: '05001',
        managerName: 'Andrés Salazar',
        riskLevel: 'MEDIUM',
      },
      {
        id: 3,
        code: 'CAL-01',
        name: 'Sucursal Cali Sur',
        address: 'Avenida 5N # 23-10',
        phone: '6025550303',
        municipality: 'Cali',
        department: 'Valle del Cauca',
        daneCode: '76001',
        managerName: 'Paula Rojas',
        riskLevel: 'HIGH',
      },
    ],
    clients: [
      {
        id: 1,
        documentNumber: '1020304050',
        fullName: 'María Fernanda López',
        email: 'maria.lopez@example.test',
        phone: '3005551001',
        segment: 'STANDARD',
        officeId: 1,
        birthDate: '1988-03-14',
        clientType: 'PERSONA_NATURAL',
      },
      {
        id: 2,
        documentNumber: '1030405060',
        fullName: 'Carlos Andrés Ramírez',
        email: 'carlos.ramirez@example.test',
        phone: '3105551002',
        segment: 'PREMIUM',
        officeId: 1,
        birthDate: '1979-11-02',
        clientType: 'PERSONA_NATURAL',
      },
      {
        id: 3,
        documentNumber: '1040506070',
        fullName: 'Comercializadora El Roble S.A.S.',
        email: 'tesoreria@elroble.example.test',
        phone: '6015551003',
        segment: 'PYME',
        officeId: 2,
        birthDate: null,
        clientType: 'PERSONA_JURIDICA',
      },
      {
        id: 4,
        documentNumber: '1050607080',
        fullName: 'Luis Alberto Gómez',
        email: 'luis.gomez@example.test',
        phone: '3205551004',
        segment: 'VIP',
        officeId: 2,
        birthDate: '1965-07-21',
        clientType: 'PERSONA_NATURAL',
      },
      {
        id: 5,
        documentNumber: '1060708090',
        fullName: 'Diana Carolina Torres',
        email: 'diana.torres@example.test',
        phone: '3155551005',
        segment: 'INDEPENDIENTE',
        officeId: 3,
        birthDate: '1994-01-30',
        clientType: 'PERSONA_NATURAL',
      },
      {
        id: 6,
        documentNumber: '1070809010',
        fullName: 'Servicios Integrales del Pacífico Ltda.',
        email: 'finanzas@sipacifico.example.test',
        phone: '6025551006',
        segment: 'PYME',
        officeId: 3,
        birthDate: null,
        clientType: 'PERSONA_JURIDICA',
      },
    ],
    employees: [
      {
        id: 1,
        documentNumber: '80111222',
        fullName: 'Laura Méndez',
        role: 'GERENTE_SUCURSAL',
        branchName: 'Sucursal Bogotá Centro',
        officeId: 1,
        active: true,
        deactivatedBy: null,
        deactivatedAt: null,
      },
      {
        id: 2,
        documentNumber: '80222333',
        fullName: 'Jorge Castaño',
        role: 'ASESOR_COMERCIAL',
        branchName: 'Sucursal Bogotá Centro',
        officeId: 1,
        active: true,
        deactivatedBy: null,
        deactivatedAt: null,
      },
      {
        id: 3,
        documentNumber: '80333444',
        fullName: 'Sandra Milena Ruiz',
        role: 'ANALISTA_RIESGOS',
        branchName: 'Oficina central de riesgos',
        officeId: 1,
        active: true,
        deactivatedBy: null,
        deactivatedAt: null,
      },
      {
        id: 4,
        documentNumber: '80444555',
        fullName: 'Andrés Salazar',
        role: 'DIRECTOR_SUCURSAL',
        branchName: 'Sucursal Medellín',
        officeId: 2,
        active: true,
        deactivatedBy: null,
        deactivatedAt: null,
      },
      {
        id: 5,
        documentNumber: '80555666',
        fullName: 'Mónica Herrera',
        role: 'CAJERO',
        branchName: 'Sucursal Cali Sur',
        officeId: 3,
        active: true,
        deactivatedBy: null,
        deactivatedAt: null,
      },
    ],
    policies: [
      {
        id: 1,
        policyName: 'Política general de crédito 2026',
        minScore: 55,
        maxAmountAutoApprove: 5000000,
        lowRiskMinScore: 80,
        mediumRiskMinScore: 60,
        defaultAmortizationMethod: 'FRENCH',
        lowRiskAnnualRate: 12,
        mediumRiskAnnualRate: 18,
        highRiskAnnualRate: 24,
        minimumMonthlyIncome: 1750905,
        maxPaymentToIncomeRatio: 30,
        maxDebtToIncomeRatio: 40,
        requireCodebtorBelowMinimumIncome: true,
        revision: 1,
        createdBy: 'demo.gerente_riesgo',
        updatedBy: 'demo.gerente_riesgo',
        updatedAt: '2026-01-02T08:05:00.000Z',
        changeReason: 'Política inicial',
        approvalRules: [
          {
            id: 1,
            minAmount: 0,
            maxAmount: 5000000,
            officeCode: null,
            officeRiskLevel: null,
            clientRiskLevel: null,
            requiredRole: 'ANALISTA_RIESGOS',
            officeScoped: false,
            priority: 10,
            active: true,
          },
          {
            id: 2,
            minAmount: 5000000.01,
            maxAmount: 20000000,
            officeCode: null,
            officeRiskLevel: null,
            clientRiskLevel: null,
            requiredRole: 'GERENTE_SUCURSAL',
            officeScoped: true,
            priority: 20,
            active: true,
          },
          {
            id: 3,
            minAmount: 20000000.01,
            maxAmount: null,
            officeCode: null,
            officeRiskLevel: null,
            clientRiskLevel: null,
            requiredRole: 'GERENTE_RIESGO',
            officeScoped: false,
            priority: 30,
            active: true,
          },
          {
            id: 4,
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
      },
    ],
    organizationProfile: {
      id: 1,
      legalName: 'Entidad de Crédito Demo S.A.',
      tradeName: 'Crédito Fácil',
      nit: '900123456-1',
      address: 'Calle 26 # 13-45',
      municipality: 'Bogotá D.C.',
      department: 'Cundinamarca',
      phone: '6015550101',
      email: 'contacto@creditofacil.co',
      website: 'www.creditofacil.co',
      updatedBy: null,
      updatedAt: null,
      schedules: [
        { dayOfWeek: 1, openingTime: '08:00', closingTime: '17:00', active: true },
        { dayOfWeek: 2, openingTime: '08:00', closingTime: '17:00', active: true },
        { dayOfWeek: 3, openingTime: '08:00', closingTime: '17:00', active: true },
        { dayOfWeek: 4, openingTime: '08:00', closingTime: '17:00', active: true },
        { dayOfWeek: 5, openingTime: '08:00', closingTime: '17:00', active: true },
        { dayOfWeek: 6, openingTime: '09:00', closingTime: '13:00', active: true },
        { dayOfWeek: 7, openingTime: '00:00', closingTime: '00:00', active: false },
      ],
    },
    credits: [
      {
        id: 1,
        clientId: 1,
        requestedAmount: 8500000,
        termMonths: 36,
        status: 'UNDER_RISK_REVIEW',
        createdBy: 'demo.asesor_comercial',
        riskScore: 45,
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
        amortizationMethod: null,
        annualInterestRate: null,
        totalInterest: null,
        totalPayable: null,
        firstDueDate: null,
        finalDueDate: null,
        planFrozenAt: null,
        installments: [],
      },
      {
        id: 2,
        clientId: 2,
        requestedAmount: 4200000,
        termMonths: 24,
        status: 'APPROVED',
        createdBy: 'demo.asesor_comercial',
        riskScore: 70,
        riskResult: 'APPROVED',
        clientRiskLevel: 'MEDIUM',
        riskEvaluationId: 2,
        officeId: 1,
        officeCode: 'BOG-01',
        officeRiskLevel: 'LOW',
        requiredApprovalRole: 'ANALISTA_RIESGOS',
        approvalOfficeScoped: false,
        approvedBy: 'demo.analista_riesgos',
        approvalReason: null,
        overrideApplied: false,
        approvedAt: '2026-10-22T14:30:00Z',
        amortizationMethod: null,
        annualInterestRate: null,
        totalInterest: null,
        totalPayable: null,
        firstDueDate: null,
        finalDueDate: null,
        planFrozenAt: null,
        installments: [],
      },
      {
        id: 3,
        clientId: 5,
        requestedAmount: 3000000,
        termMonths: 12,
        status: 'DISBURSED',
        createdBy: 'demo.asesor_comercial',
        riskScore: 60,
        riskResult: 'APPROVED',
        clientRiskLevel: 'MEDIUM',
        riskEvaluationId: 3,
        officeId: 3,
        officeCode: 'CAL-01',
        officeRiskLevel: 'HIGH',
        requiredApprovalRole: 'ANALISTA_RIESGOS',
        approvalOfficeScoped: false,
        approvedBy: 'demo.analista_riesgos',
        approvalReason: null,
        overrideApplied: false,
        approvedAt: '2026-10-18T09:15:00Z',
        amortizationMethod: null,
        annualInterestRate: null,
        totalInterest: null,
        totalPayable: null,
        firstDueDate: null,
        finalDueDate: null,
        planFrozenAt: null,
        installments: [],
      },
      {
        id: 4,
        clientId: 3,
        requestedAmount: 12000000,
        termMonths: 48,
        status: 'PENDING_RISK',
        createdBy: 'demo.asesor_comercial',
        riskScore: null,
        riskResult: null,
        clientRiskLevel: null,
        riskEvaluationId: null,
        officeId: 2,
        officeCode: 'MED-01',
        officeRiskLevel: 'MEDIUM',
        requiredApprovalRole: null,
        approvalOfficeScoped: false,
        approvedBy: null,
        approvalReason: null,
        overrideApplied: false,
        approvedAt: null,
        amortizationMethod: null,
        annualInterestRate: null,
        totalInterest: null,
        totalPayable: null,
        firstDueDate: null,
        finalDueDate: null,
        planFrozenAt: null,
        installments: [],
      },
      {
        id: 5,
        clientId: 6,
        requestedAmount: 25000000,
        termMonths: 60,
        status: 'REJECTED',
        createdBy: 'demo.asesor_comercial',
        riskScore: 20,
        riskResult: 'REJECTED',
        clientRiskLevel: 'HIGH',
        riskEvaluationId: 4,
        officeId: 3,
        officeCode: 'CAL-01',
        officeRiskLevel: 'HIGH',
        requiredApprovalRole: null,
        approvalOfficeScoped: false,
        approvedBy: null,
        approvalReason: null,
        overrideApplied: false,
        approvedAt: null,
        amortizationMethod: null,
        annualInterestRate: null,
        totalInterest: null,
        totalPayable: null,
        firstDueDate: null,
        finalDueDate: null,
        planFrozenAt: null,
        installments: [],
      },
    ],
    riskEvaluations: [
      {
        id: 1,
        creditRequestId: 1,
        score: 45,
        result: 'MANUAL_REVIEW',
        riskLevel: 'HIGH',
        policyId: 1,
        policyMinScore: 55,
        policyMaxAmountAutoApprove: 5000000,
      },
      {
        id: 2,
        creditRequestId: 2,
        score: 70,
        result: 'APPROVED',
        riskLevel: 'MEDIUM',
        policyId: 1,
        policyMinScore: 55,
        policyMaxAmountAutoApprove: 5000000,
      },
      {
        id: 3,
        creditRequestId: 3,
        score: 60,
        result: 'APPROVED',
        riskLevel: 'MEDIUM',
        policyId: 1,
        policyMinScore: 55,
        policyMaxAmountAutoApprove: 5000000,
      },
      {
        id: 4,
        creditRequestId: 5,
        score: 20,
        result: 'REJECTED',
        riskLevel: 'HIGH',
        policyId: 1,
        policyMinScore: 55,
        policyMaxAmountAutoApprove: 5000000,
      },
    ],
  };
  const policy = data.policies[0];
  const financialDefaults: FinancialFields = {
    monthlyIncome: null,
    otherMonthlyObligations: 0,
    incomeProofReference: null,
    applicantPep: false,
    applicantForeignTaxResident: false,
    coDebtor: null,
    monthlyPayment: null,
    paymentToIncomeRatio: null,
    debtToIncomeRatio: null,
    financialDecision: null,
    financialEvaluationReason: null,
    policyMinimumMonthlyIncome: null,
    policyMaxPaymentToIncomeRatio: null,
    policyMaxDebtToIncomeRatio: null,
    policyRequireCodebtorBelowMinimumIncome: false,
    complianceRequired: false,
    complianceStatus: 'NOT_REQUIRED',
    complianceReviewedBy: null,
    complianceReviewedAt: null,
    complianceNotes: null,
  };
  const rejectionDefaults = {
    rejectedBy: null,
    rejectedAt: null,
    rejectionReason: null,
  };
  const disbursementDefaults = {
    disbursedBy: null,
    disbursedAt: null,
    disbursementBankName: null,
    disbursementAccountType: null,
    maskedDisbursementAccountNumber: null,
    disbursementReference: null,
    netDisbursementAmount: null,
  };
  return {
    ...data,
    credits: data.credits.map((credit) => {
      const withDefaults: Credit = {
        ...financialDefaults,
        ...rejectionDefaults,
        ...disbursementDefaults,
        ...credit,
      };
      if (
        !withDefaults.clientRiskLevel ||
        withDefaults.status === 'REJECTED' ||
        withDefaults.status === 'PENDING_RISK'
      ) {
        return withDefaults;
      }
      const method = policy.defaultAmortizationMethod;
      const rate = annualRateForRisk(policy, withDefaults.clientRiskLevel);
      const base = withDefaults.approvedAt ? new Date(withDefaults.approvedAt) : new Date();
      const plan = calculateFinancialPlan(
        withDefaults.requestedAmount,
        withDefaults.termMonths,
        rate,
        method,
        base,
      );
      const monthlyIncome = 4000000;
      const monthlyPayment = Math.max(...plan.installments.map((installment) => installment.total));
      const paymentToIncomeRatio = Math.round((monthlyPayment / monthlyIncome) * 10000) / 100;
      return {
        ...withDefaults,
        amortizationMethod: method,
        annualInterestRate: rate,
        totalInterest: plan.totalInterest,
        totalPayable: plan.totalPayable,
        firstDueDate: plan.firstDueDate,
        finalDueDate: plan.finalDueDate,
        planFrozenAt:
          withDefaults.status === 'APPROVED' || withDefaults.status === 'DISBURSED'
            ? withDefaults.approvedAt
            : null,
        installments: plan.installments,
        monthlyIncome,
        incomeProofReference: 'demo/soportes/ingreso.pdf',
        monthlyPayment,
        paymentToIncomeRatio,
        debtToIncomeRatio: paymentToIncomeRatio,
        financialDecision: 'PASS',
        financialEvaluationReason: `Capacidad de pago viable (RCI ${paymentToIncomeRatio}%, DTI ${paymentToIncomeRatio}%).`,
        policyMinimumMonthlyIncome: policy.minimumMonthlyIncome,
        policyMaxPaymentToIncomeRatio: policy.maxPaymentToIncomeRatio,
        policyMaxDebtToIncomeRatio: policy.maxDebtToIncomeRatio,
        policyRequireCodebtorBelowMinimumIncome: policy.requireCodebtorBelowMinimumIncome,
        complianceStatus: 'NOT_REQUIRED',
      };
    }),
  };
}
