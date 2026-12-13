import { buildApprovalReceiptContent, buildDisbursementReceiptContent } from './receipt';
import { Client, Credit, OrganizationProfile } from '../../core/models/models';

const approvedCredit: Credit = {
  id: 2,
  clientId: 2,
  requestedAmount: 4_200_000,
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
  rejectedBy: null,
  rejectedAt: null,
  rejectionReason: null,
  amortizationMethod: 'FRENCH',
  annualInterestRate: 18,
  totalInterest: 813_600,
  totalPayable: 5_013_600,
  firstDueDate: '2026-11-22',
  finalDueDate: '2028-10-22',
  planFrozenAt: '2026-10-22T14:30:00Z',
  monthlyIncome: 4_000_000,
  otherMonthlyObligations: 300_000,
  incomeProofReference: 'soporte/ingreso.pdf',
  applicantPep: false,
  applicantForeignTaxResident: false,
  coDebtor: null,
  monthlyPayment: 209_236.4,
  paymentToIncomeRatio: 5.23,
  debtToIncomeRatio: 12.73,
  financialDecision: 'PASS',
  financialEvaluationReason: 'Capacidad de pago viable (RCI 5.23%, DTI 12.73%).',
  policyMinimumMonthlyIncome: 1_750_905,
  policyMaxPaymentToIncomeRatio: 30,
  policyMaxDebtToIncomeRatio: 40,
  policyRequireCodebtorBelowMinimumIncome: true,
  complianceRequired: false,
  complianceStatus: 'NOT_REQUIRED',
  complianceReviewedBy: null,
  complianceReviewedAt: null,
  complianceNotes: null,
  disbursedBy: null,
  disbursedAt: null,
  disbursementBankName: null,
  disbursementAccountType: null,
  maskedDisbursementAccountNumber: null,
  disbursementReference: null,
  netDisbursementAmount: null,
  installments: [
    {
      installmentNumber: 1,
      dueDate: '2026-11-22',
      openingBalance: 4_200_000,
      principal: 146_236.4,
      interest: 63_000,
      total: 209_236.4,
      closingBalance: 4_053_763.6,
    },
  ],
};

const client: Client = {
  id: 2,
  documentNumber: '123456789',
  fullName: 'Carlos Andrés Ramírez',
  email: 'carlos@example.test',
  phone: '3000000000',
  segment: 'STANDARD',
  officeId: 1,
  birthDate: '1979-11-02',
  clientType: 'PERSONA_NATURAL',
};

const organization: OrganizationProfile = {
  id: 1,
  legalName: 'Cooperativa de Prueba S.A.',
  tradeName: 'Cooperativa de Prueba',
  nit: '900123456-7',
  address: 'Calle 1 # 2-3',
  municipality: 'Bogotá',
  department: 'Cundinamarca',
  phone: '6010000000',
  email: 'contacto@example.test',
  website: null,
  updatedBy: null,
  updatedAt: null,
  schedules: [],
};

describe('credit receipts', () => {
  it('builds a separate approval receipt with actual organization and client details', () => {
    const content = buildApprovalReceiptContent(approvedCredit, client, organization);
    expect(content.title).toBe('Comprobante de aprobación de crédito #2');
    expect(content.demoDisclaimer).toBe('Documento de demostración — sin validez bancaria');
    expect(content.rows).toEqual(
      expect.arrayContaining([
        { label: 'Entidad', value: 'Cooperativa de Prueba S.A.' },
        { label: 'NIT', value: '900123456-7' },
        { label: 'Cliente', value: 'Carlos Andrés Ramírez' },
        { label: 'Documento del cliente', value: '123456789' },
        { label: 'Solicitud', value: '#2' },
        { label: 'Aprobada por', value: 'demo.analista_riesgos' },
        expect.objectContaining({ label: 'Monto solicitado' }),
        expect.objectContaining({ label: 'Método de amortización' }),
        expect.objectContaining({ label: 'Total pagadero' }),
      ]),
    );
  });

  it('includes the frozen schedule and payment day in the approval receipt', () => {
    const content = buildApprovalReceiptContent(approvedCredit, client, organization);
    expect(content.installments).toHaveLength(1);
    expect(content.rows.find((row) => row.label === 'Método de amortización')?.value).toContain(
      'Francés',
    );
    expect(content.rows.find((row) => row.label === 'Día de pago')?.value).toBe('22');
  });

  it('builds a separate disbursement receipt with only captured payment data', () => {
    const disbursedCredit: Credit = {
      ...approvedCredit,
      status: 'DISBURSED',
      disbursedBy: 'cajero',
      disbursedAt: '2026-10-25T10:00:00Z',
      disbursementBankName: 'Banco Ejemplo',
      disbursementAccountType: 'SAVINGS',
      maskedDisbursementAccountNumber: '**** 4321',
      disbursementReference: null,
      netDisbursementAmount: 4_000_000,
    };
    const content = buildDisbursementReceiptContent(disbursedCredit, client, organization);
    expect(content.title).toBe('Comprobante de desembolso de crédito #2');
    expect(content.demoDisclaimer).toBe('Documento de demostración — sin validez bancaria');
    expect(content.rows).toEqual(
      expect.arrayContaining([
        { label: 'Banco', value: 'Banco Ejemplo' },
        { label: 'Tipo de cuenta', value: 'Ahorros' },
        { label: 'Cuenta destino', value: '**** 4321' },
        { label: 'Referencia de transacción', value: 'No registrado' },
        expect.objectContaining({
          label: 'Monto neto desembolsado',
          value: expect.stringContaining('4.000.000'),
        }),
      ]),
    );
    expect(JSON.stringify(content)).not.toContain('43214321');
  });

  it('uses explicit missing-data labels and keeps the demo disclaimer on non-demo receipts', () => {
    const incomplete: Credit = {
      ...approvedCredit,
      approvedBy: null,
      approvedAt: null,
      monthlyPayment: null,
      totalInterest: null,
      totalPayable: null,
      firstDueDate: null,
      finalDueDate: null,
    };
    const content = buildApprovalReceiptContent(incomplete, client, organization);
    expect(content.demoDisclaimer).toBe('Documento de demostración — sin validez bancaria');
    expect(content.rows).toEqual(
      expect.arrayContaining([
        { label: 'Aprobada por', value: 'No registrado' },
        { label: 'Fecha de aprobación', value: 'No registrado' },
        { label: 'Cuota', value: 'No registrado' },
        { label: 'Total intereses', value: 'No registrado' },
        { label: 'Total pagadero', value: 'No registrado' },
        { label: 'Primera fecha de pago', value: 'No registrado' },
        { label: 'Día de pago', value: 'No registrado' },
      ]),
    );
  });
});
