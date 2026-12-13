import { RULE_OPERATOR_LABELS } from './labels';
import {
  Policy,
  PolicyRequest,
  PolicyRule,
  PolicyRuleCondition,
  PolicyVariable,
  RuleStage,
  RuleTestRequest,
} from './models/models';

/**
 * Arma una nueva versión de la política con las reglas editadas y conserva el resto de la
 * versión vigente tal como está. El backend crea la versión nueva y retira la anterior.
 */
export function policyRequestWithRules(
  policy: Policy,
  rules: PolicyRule[],
  changeReason: string,
): PolicyRequest {
  return {
    policyName: policy.policyName,
    minScore: policy.minScore,
    maxAmountAutoApprove: policy.maxAmountAutoApprove,
    lowRiskMinScore: policy.lowRiskMinScore ?? 80,
    mediumRiskMinScore: policy.mediumRiskMinScore ?? 60,
    defaultAmortizationMethod: policy.defaultAmortizationMethod,
    lowRiskAnnualRate: policy.lowRiskAnnualRate,
    mediumRiskAnnualRate: policy.mediumRiskAnnualRate,
    highRiskAnnualRate: policy.highRiskAnnualRate,
    minimumMonthlyIncome: policy.minimumMonthlyIncome,
    maxPaymentToIncomeRatio: policy.maxPaymentToIncomeRatio,
    maxDebtToIncomeRatio: policy.maxDebtToIncomeRatio,
    requireCodebtorBelowMinimumIncome: policy.requireCodebtorBelowMinimumIncome,
    changeReason: changeReason.trim(),
    rules,
    approvalRules: policy.approvalRules.map((rule) => ({
      minAmount: rule.minAmount,
      maxAmount: rule.maxAmount,
      officeCode: rule.officeCode,
      officeRiskLevel: rule.officeRiskLevel,
      clientRiskLevel: rule.clientRiskLevel,
      requiredRole: rule.requiredRole,
      officeScoped: rule.officeScoped,
      priority: rule.priority,
      active: rule.active,
    })),
  };
}

/** Etapa de una regla; las reglas de versiones anteriores a las etapas son de análisis. */
export function ruleStage(rule: PolicyRule): RuleStage {
  return rule.stage ?? 'ANALYSIS';
}

/**
 * Texto legible de una condición, p. ej. "Ingreso mensual menor que 1 × salario mínimo" o
 * "Monto solicitado mayor que 10 × Ingreso mensual".
 */
export function describeCondition(
  condition: PolicyRuleCondition,
  label?: string,
  labelOf: (code: string) => string | undefined = () => undefined,
): string {
  const operator = RULE_OPERATOR_LABELS[condition.operator] ?? condition.operator;
  let threshold: string;
  if (condition.compareVariableCode) {
    const other = labelOf(condition.compareVariableCode) ?? condition.compareVariableCode;
    threshold = condition.multiplier == null ? other : `${condition.multiplier} × ${other}`;
  } else if (condition.referenceCode) {
    threshold = `${condition.multiplier ?? 1} × salario mínimo`;
  } else if (condition.operator === 'BETWEEN') {
    threshold = (condition.literalValue ?? '').split(',').map((value) => value.trim()).join(' y ');
  } else {
    threshold = condition.literalValue ?? '';
  }
  return `${label ?? condition.variableCode} ${operator} ${threshold}`;
}

/** Condiciones agrupadas por groupIndex, en orden: dentro de un grupo es Y; entre grupos, O. */
export function conditionGroups<T extends { groupIndex?: number }>(conditions: T[]): T[][] {
  const groups = new Map<number, T[]>();
  for (const condition of conditions) {
    const index = condition.groupIndex ?? 0;
    groups.set(index, [...(groups.get(index) ?? []), condition]);
  }
  return [...groups.keys()].sort((a, b) => a - b).map((index) => groups.get(index) ?? []);
}

/** Variables activas con valor en la etapa, para ofrecer en el editor de esa etapa. */
export function variablesForStage(variables: PolicyVariable[], stage: RuleStage): PolicyVariable[] {
  return variables.filter((variable) => variable.status === 'ACTIVE' && variable.stages.includes(stage));
}

/**
 * Prepara la prueba de una regla: resuelve el salario mínimo vigente igual que policies-service
 * (salario × multiplicador, 2 decimales) e incluye las fórmulas de las variables derivadas usadas.
 */
export function ruleTestRequest(
  rule: PolicyRule,
  variables: PolicyVariable[],
  minimumWage: number | null,
  facts: Record<string, string>,
): RuleTestRequest {
  const byCode = new Map(variables.map((variable) => [variable.code, variable]));
  const used = new Set(
    rule.conditions.flatMap((condition) =>
      condition.compareVariableCode ? [condition.variableCode, condition.compareVariableCode] : [condition.variableCode],
    ),
  );
  const cleanFacts: Record<string, string> = {};
  for (const [code, value] of Object.entries(facts)) {
    if (value != null && String(value).trim() !== '') {
      cleanFacts[code] = String(value).trim();
    }
  }
  return {
    rule: {
      code: rule.code,
      name: rule.name,
      message: rule.message,
      action: rule.action,
      stage: ruleStage(rule),
      requiredRole: rule.requiredRole ?? null,
      conditions: rule.conditions.map((condition) => {
        let threshold = condition.literalValue;
        if (condition.referenceCode === 'MINIMUM_WAGE_BASE') {
          if (minimumWage == null) {
            throw new Error('No hay salario mínimo vigente para resolver el umbral.');
          }
          threshold = (minimumWage * (condition.multiplier ?? 1)).toFixed(2);
        }
        return {
          variableCode: condition.variableCode,
          variableLabel: byCode.get(condition.variableCode)?.label ?? condition.variableCode,
          dataType: byCode.get(condition.variableCode)?.dataType ?? 'TEXT',
          operator: condition.operator,
          threshold: condition.compareVariableCode ? null : threshold,
          multiplier: condition.compareVariableCode ? condition.multiplier : null,
          groupIndex: condition.groupIndex ?? 0,
          compareVariableCode: condition.compareVariableCode ?? null,
        };
      }),
    },
    derivedVariables: [...used]
      .map((code) => byCode.get(code))
      .filter((variable): variable is PolicyVariable => variable?.sourceType === 'DERIVED' && !!variable.expression)
      .map((variable) => ({ code: variable.code, label: variable.label, expression: variable.expression as string })),
    facts: cleanFacts,
  };
}

/** Variables que el usuario debe llenar para probar la regla: las directas y las de las fórmulas. */
export function ruleTestInputs(rule: PolicyRule, variables: PolicyVariable[]): PolicyVariable[] {
  const byCode = new Map(variables.map((variable) => [variable.code, variable]));
  const codes = new Set<string>();
  const add = (code: string | null | undefined) => {
    const variable = code ? byCode.get(code) : undefined;
    if (!variable) {
      return;
    }
    if (variable.sourceType === 'DERIVED') {
      (variable.expression?.match(/[A-Z][A-Z0-9_]*/g) ?? [])
        .filter((token) => token !== 'MIN' && token !== 'MAX')
        .forEach((token) => codes.add(token));
    } else {
      codes.add(variable.code);
    }
  };
  rule.conditions.forEach((condition) => {
    add(condition.variableCode);
    add(condition.compareVariableCode);
  });
  return [...codes].map((code) => byCode.get(code)).filter((variable): variable is PolicyVariable => !!variable);
}
