import {
  conditionGroups,
  describeCondition,
  policyRequestWithRules,
  ruleTestInputs,
  ruleTestRequest,
  variablesForStage,
} from './policy-rules';
import { Policy, PolicyRule, PolicyVariable } from './models/models';

function variable(code: string, overrides: Partial<PolicyVariable> = {}): PolicyVariable {
  return {
    code,
    label: code.toLowerCase(),
    dataType: 'NUMBER',
    sourceType: 'REQUEST',
    expression: null,
    stages: ['ANALYSIS', 'APPROVAL', 'DISBURSEMENT'],
    status: 'ACTIVE',
    description: null,
    updatedBy: null,
    updatedAt: null,
    ...overrides,
  };
}

const catalog: PolicyVariable[] = [
  variable('MONTHLY_INCOME'),
  variable('REQUESTED_AMOUNT'),
  variable('OTHER_MONTHLY_OBLIGATIONS', { stages: ['APPROVAL', 'DISBURSEMENT'] }),
  variable('RISK_GROUP', { dataType: 'TEXT', sourceType: 'PROVIDER' }),
  variable('OLD', { status: 'INACTIVE' }),
  variable('DEBT_RATIO', {
    sourceType: 'DERIVED',
    expression: 'MAX(OTHER_MONTHLY_OBLIGATIONS, 0) / MONTHLY_INCOME',
    stages: ['APPROVAL'],
  }),
];

const policy: Policy = {
  id: 3,
  policyName: 'Política vigente',
  minScore: 50,
  maxAmountAutoApprove: 5_000_000,
  lowRiskMinScore: null,
  mediumRiskMinScore: 65,
  defaultAmortizationMethod: 'FRENCH',
  lowRiskAnnualRate: 12,
  mediumRiskAnnualRate: 18,
  highRiskAnnualRate: 24,
  minimumMonthlyIncome: 1_750_905,
  maxPaymentToIncomeRatio: 30,
  maxDebtToIncomeRatio: 40,
  requireCodebtorBelowMinimumIncome: true,
  revision: 4,
  createdBy: 'gerente',
  updatedBy: 'gerente',
  updatedAt: '2026-12-01T10:00:00Z',
  changeReason: 'Ajuste',
  approvalRules: [
    {
      id: 9,
      minAmount: 0,
      maxAmount: null,
      officeCode: null,
      officeRiskLevel: null,
      clientRiskLevel: null,
      requiredRole: 'GERENTE_RIESGO',
      officeScoped: false,
      priority: 100,
      active: true,
    },
  ],
};

const rule: PolicyRule = {
  code: 'GR_LOW_INCOME',
  name: 'Ingreso bajo',
  message: 'Verifique el ingreso',
  action: 'RETURN_FOR_CORRECTION',
  conditions: [
    { variableCode: 'RISK_GROUP', operator: 'IN', literalValue: 'GR0,GR7', referenceCode: null, multiplier: null },
    {
      variableCode: 'MONTHLY_INCOME',
      operator: 'LT',
      literalValue: null,
      referenceCode: 'MINIMUM_WAGE_BASE',
      multiplier: 1,
    },
  ],
};

describe('policy rules', () => {
  it('keeps the current policy values and replaces only the rules', () => {
    const request = policyRequestWithRules(policy, [rule], '  Nueva regla  ');

    expect(request.rules).toEqual([rule]);
    expect(request.changeReason).toBe('Nueva regla');
    expect(request.policyName).toBe('Política vigente');
    expect(request.lowRiskMinScore).toBe(80);
    expect(request.approvalRules).toEqual([
      {
        minAmount: 0,
        maxAmount: null,
        officeCode: null,
        officeRiskLevel: null,
        clientRiskLevel: null,
        requiredRole: 'GERENTE_RIESGO',
        officeScoped: false,
        priority: 100,
        active: true,
      },
    ]);
    expect('id' in request.approvalRules[0]).toBe(false);
  });

  it('describes literal and minimum wage thresholds', () => {
    expect(describeCondition(rule.conditions[0], 'Grupo de riesgo')).toBe('Grupo de riesgo está en GR0,GR7');
    expect(describeCondition(rule.conditions[1])).toBe('MONTHLY_INCOME menor que 1 × salario mínimo');
  });

  it('describes between ranges and comparisons with another variable', () => {
    expect(
      describeCondition({
        variableCode: 'REQUESTED_AMOUNT', operator: 'BETWEEN', literalValue: '5000000,20000000',
        referenceCode: null, multiplier: null,
      }, 'Monto'),
    ).toBe('Monto está entre 5000000 y 20000000');
    expect(
      describeCondition(
        { variableCode: 'REQUESTED_AMOUNT', operator: 'GT', literalValue: null, referenceCode: null,
          multiplier: 10, compareVariableCode: 'MONTHLY_INCOME' },
        'Monto',
        (code) => (code === 'MONTHLY_INCOME' ? 'Ingreso' : undefined),
      ),
    ).toBe('Monto mayor que 10 × Ingreso');
  });

  it('groups conditions by index so groups read as OR', () => {
    const groups = conditionGroups([
      { groupIndex: 1, id: 'c' },
      { id: 'a' },
      { groupIndex: 0, id: 'b' },
    ]);
    expect(groups.map((group) => group.map((item) => item.id))).toEqual([['a', 'b'], ['c']]);
  });

  it('offers only active variables available in the stage', () => {
    expect(variablesForStage(catalog, 'ANALYSIS').map((item) => item.code)).toEqual([
      'MONTHLY_INCOME', 'REQUESTED_AMOUNT', 'RISK_GROUP',
    ]);
    expect(variablesForStage(catalog, 'APPROVAL').map((item) => item.code)).toContain('DEBT_RATIO');
  });

  it('resolves minimum wage thresholds and sends formulas of derived variables', () => {
    const approval: PolicyRule = {
      code: 'HIGH_DEBT', name: 'Deuda alta', message: 'Escalar', action: 'REQUIRE_ROLE',
      stage: 'APPROVAL', requiredRole: 'GERENTE_RIESGO',
      conditions: [
        { variableCode: 'DEBT_RATIO', operator: 'GT', literalValue: '0.4', referenceCode: null, multiplier: null },
        { variableCode: 'MONTHLY_INCOME', operator: 'LT', literalValue: null, referenceCode: 'MINIMUM_WAGE_BASE',
          multiplier: 1.5, groupIndex: 1 },
      ],
    };

    const request = ruleTestRequest(approval, catalog, 1_750_905, {
      MONTHLY_INCOME: ' 2000000 ', OTHER_MONTHLY_OBLIGATIONS: '', REQUESTED_AMOUNT: '1',
    });

    expect(request.rule.conditions[1].threshold).toBe('2626357.50');
    expect(request.rule.conditions[1].groupIndex).toBe(1);
    expect(request.derivedVariables.map((item) => item.code)).toEqual(['DEBT_RATIO']);
    expect(request.facts).toEqual({ MONTHLY_INCOME: '2000000', REQUESTED_AMOUNT: '1' });
    expect(ruleTestInputs(approval, catalog).map((item) => item.code)).toEqual([
      'OTHER_MONTHLY_OBLIGATIONS', 'MONTHLY_INCOME',
    ]);
    expect(() => ruleTestRequest(approval, catalog, null, {})).toThrowError(/salario mínimo/);
  });
});
