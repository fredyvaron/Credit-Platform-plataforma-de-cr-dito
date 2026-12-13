import { groupFailedConditions } from './risk-evaluation-dialog';
import { RiskEvaluationCondition } from '../models/models';

function condition(ruleCode: string, variableCode: string): RiskEvaluationCondition {
  return {
    ruleCode,
    ruleName: `Regla ${ruleCode}`,
    ruleMessage: `Mensaje ${ruleCode}`,
    variableCode,
    variableLabel: variableCode,
    operator: 'EQ',
    threshold: 'x',
    actualValue: 'x',
    referenceCode: null,
    referenceYear: null,
    multiplier: null,
  };
}

describe('groupFailedConditions', () => {
  it('shows each failed rule once with all its conditions in order', () => {
    const groups = groupFailedConditions([
      condition('AGE_MIN_18', 'CLIENT_TYPE'),
      condition('AGE_MIN_18', 'APPLICANT_AGE'),
      condition('GR_LOW_INCOME', 'RISK_GROUP'),
    ]);

    expect(groups.map((group) => group.code)).toEqual(['AGE_MIN_18', 'GR_LOW_INCOME']);
    expect(groups[0].conditions.map((item) => item.variableCode)).toEqual(['CLIENT_TYPE', 'APPLICANT_AGE']);
    expect(groups[0].message).toBe('Mensaje AGE_MIN_18');
  });
});
