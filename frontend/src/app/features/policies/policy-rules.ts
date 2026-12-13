import { LowerCasePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormArray, FormBuilder, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { apiErrorMessage } from '../../core/api-error';
import { AuthSession } from '../../core/auth/auth-session.service';
import { canTestRules, canWritePolicies } from '../../core/capabilities';
import {
  RULE_ACTION_LABELS,
  RULE_ACTIONS_BY_STAGE,
  RULE_OPERATOR_LABELS,
  RULE_REQUIRED_ROLES,
  RULE_STAGE_LABELS,
  ROLE_LABELS,
} from '../../core/labels';
import {
  MinimumWage,
  Policy,
  PolicyRule,
  PolicyRuleCondition,
  PolicyVariable,
  RuleAction,
  RuleOperator,
  RuleStage,
} from '../../core/models/models';
import {
  conditionGroups,
  describeCondition,
  policyRequestWithRules,
  ruleStage,
  variablesForStage,
} from '../../core/policy-rules';
import { PoliciesApi } from './policies-api.service';
import { RuleTestDialog, RuleTestDialogData } from './rule-test-dialog';

type ThresholdKind = 'LITERAL' | 'MINIMUM_WAGE_BASE' | 'VARIABLE';

const NUMBER_OPERATORS: RuleOperator[] = ['LT', 'LTE', 'GT', 'GTE', 'EQ', 'BETWEEN'];
const TEXT_OPERATORS: RuleOperator[] = ['EQ', 'IN', 'NOT_IN'];

type ConditionForm = FormGroup<{
  groupIndex: FormControl<number>;
  variableCode: FormControl<string>;
  operator: FormControl<RuleOperator>;
  thresholdKind: FormControl<ThresholdKind>;
  literalValue: FormControl<string>;
  compareVariableCode: FormControl<string>;
  multiplier: FormControl<number | null>;
}>;

/**
 * Reglas de la política vigente agrupadas por etapa. Al guardar se crea una versión nueva; las
 * evaluaciones ya hechas conservan la copia de las reglas con que se evaluaron.
 */
@Component({
  selector: 'app-policy-rules',
  imports: [
    LowerCasePipe,
    RouterLink,
    ReactiveFormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatProgressSpinnerModule,
    MatSelectModule,
    MatSnackBarModule,
  ],
  templateUrl: './policy-rules.html',
})
export class PolicyRules implements OnInit {
  private readonly api = inject(PoliciesApi);
  private readonly formBuilder = inject(FormBuilder);
  private readonly snackBar = inject(MatSnackBar);
  private readonly dialog = inject(MatDialog);
  private readonly auth = inject(AuthSession);

  readonly policy = signal<Policy | null>(null);
  readonly variables = signal<PolicyVariable[]>([]);
  readonly minimumWage = signal<number | null>(null);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly formError = signal<string | null>(null);
  readonly saving = signal(false);
  readonly editing = signal(false);
  readonly stages: RuleStage[] = ['ANALYSIS', 'APPROVAL', 'DISBURSEMENT'];
  readonly stageLabels = RULE_STAGE_LABELS;
  readonly actionLabels = RULE_ACTION_LABELS;
  readonly operatorLabels = RULE_OPERATOR_LABELS;
  readonly roleLabels: Record<string, string> = ROLE_LABELS;
  readonly requiredRoles = RULE_REQUIRED_ROLES;
  readonly canWrite = computed(() => {
    const session = this.auth.session();
    return session ? canWritePolicies(session) : false;
  });
  readonly canTest = computed(() => {
    const session = this.auth.session();
    return session ? canTestRules(session) : false;
  });
  readonly rulesByStage = computed(() => {
    const rules = this.policy()?.rules ?? [];
    return this.stages.map((stage) => ({ stage, rules: rules.filter((rule) => ruleStage(rule) === stage) }));
  });

  readonly form = this.formBuilder.nonNullable.group({
    rules: this.formBuilder.array<ReturnType<PolicyRules['ruleGroup']>>([]),
    changeReason: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(1000)]],
  });

  get rules(): FormArray<ReturnType<PolicyRules['ruleGroup']>> {
    return this.form.controls.rules;
  }

  conditions(ruleIndex: number): FormArray<ConditionForm> {
    return this.rules.at(ruleIndex).controls.conditions;
  }

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    forkJoin({
      policy: this.api.current(),
      variables: this.api.variables(),
      // Solo para resolver el umbral al probar reglas; si falla, la prueba lo explica.
      wages: this.api.minimumWages().pipe(catchError(() => of([] as MinimumWage[]))),
    }).subscribe({
      next: ({ policy, variables, wages }) => {
        this.policy.set(policy);
        this.variables.set(variables);
        this.minimumWage.set(currentMinimumWage(wages));
        this.resetForm(policy.rules ?? []);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error));
        this.loading.set(false);
      },
    });
  }

  label(code: string | null | undefined): string | undefined {
    return code ? this.variables().find((variable) => variable.code === code)?.label : undefined;
  }

  describe(condition: PolicyRuleCondition): string {
    return describeCondition(condition, this.label(condition.variableCode), (code) => this.label(code));
  }

  groups(rule: PolicyRule): PolicyRuleCondition[][] {
    return conditionGroups(rule.conditions);
  }

  variablesFor(ruleIndex: number): PolicyVariable[] {
    return variablesForStage(this.variables(), this.rules.at(ruleIndex).controls.stage.value);
  }

  actionsFor(ruleIndex: number): string[] {
    return RULE_ACTIONS_BY_STAGE[this.rules.at(ruleIndex).controls.stage.value] ?? [];
  }

  operatorsFor(ruleIndex: number, conditionIndex: number): RuleOperator[] {
    const code = this.conditions(ruleIndex).at(conditionIndex).controls.variableCode.value;
    const variable = this.variables().find((item) => item.code === code);
    return variable?.dataType === 'TEXT' ? TEXT_OPERATORS : NUMBER_OPERATORS;
  }

  isNumber(ruleIndex: number, conditionIndex: number): boolean {
    const code = this.conditions(ruleIndex).at(conditionIndex).controls.variableCode.value;
    return this.variables().find((item) => item.code === code)?.dataType !== 'TEXT';
  }

  numberVariablesFor(ruleIndex: number): PolicyVariable[] {
    return this.variablesFor(ruleIndex).filter((variable) => variable.dataType === 'NUMBER');
  }

  /** Al cambiar de etapa, la acción debe ser una de las permitidas en la nueva etapa. */
  stageChanged(ruleIndex: number): void {
    const rule = this.rules.at(ruleIndex).controls;
    const allowed = RULE_ACTIONS_BY_STAGE[rule.stage.value] ?? [];
    if (!allowed.includes(rule.action.value)) {
      rule.action.setValue(allowed[0] as RuleAction);
    }
  }

  startEditing(): void {
    this.resetForm(this.policy()?.rules ?? []);
    this.editing.set(true);
  }

  cancel(): void {
    this.editing.set(false);
    this.formError.set(null);
  }

  addRule(stage: RuleStage = 'ANALYSIS'): void {
    const rule = this.ruleGroup({
      code: '',
      name: '',
      message: '',
      action: (RULE_ACTIONS_BY_STAGE[stage][0] as RuleAction),
      stage,
      requiredRole: null,
      conditions: [],
    });
    rule.controls.conditions.push(this.conditionGroup(null));
    this.rules.push(rule);
  }

  removeRule(index: number): void {
    this.rules.removeAt(index);
  }

  addCondition(ruleIndex: number, groupIndex = 0): void {
    const condition = this.conditionGroup(null);
    condition.controls.groupIndex.setValue(groupIndex);
    this.conditions(ruleIndex).push(condition);
  }

  /** Un grupo nuevo se combina con O con los anteriores. */
  addOrGroup(ruleIndex: number): void {
    const next = Math.max(-1, ...this.conditions(ruleIndex).controls.map((item) => item.controls.groupIndex.value)) + 1;
    if (next > 9) {
      this.formError.set('Una regla admite hasta 10 grupos de condiciones.');
      return;
    }
    this.addCondition(ruleIndex, next);
  }

  removeCondition(ruleIndex: number, conditionIndex: number): void {
    this.conditions(ruleIndex).removeAt(conditionIndex);
  }

  test(rule: PolicyRule): void {
    const data: RuleTestDialogData = { rule, variables: this.variables(), minimumWage: this.minimumWage() };
    this.dialog.open(RuleTestDialog, { data, width: '640px', maxWidth: '94vw' });
  }

  testEdited(ruleIndex: number): void {
    this.test(this.toRule(this.rules.at(ruleIndex).getRawValue()));
  }

  save(): void {
    const policy = this.policy();
    this.formError.set(null);
    if (!policy || this.form.invalid || this.rules.controls.some((rule) => rule.controls.conditions.length === 0)) {
      this.form.markAllAsTouched();
      this.formError.set('Revise las reglas: cada una necesita código, nombre, mensaje y al menos una condición.');
      return;
    }
    const values = this.form.getRawValue();
    const rules = values.rules.map((rule) => this.toRule(rule));
    this.saving.set(true);
    this.api.saveCurrent(policyRequestWithRules(policy, rules, values.changeReason)).subscribe({
      next: (saved) => {
        this.saving.set(false);
        this.editing.set(false);
        this.policy.set(saved);
        this.snackBar.open(`Reglas guardadas en la revisión ${saved.revision}.`, 'Cerrar', {
          duration: 4000,
        });
      },
      error: (error: unknown) => {
        this.saving.set(false);
        this.formError.set(apiErrorMessage(error));
      },
    });
  }

  private toRule(rule: ReturnType<ReturnType<PolicyRules['ruleGroup']>['getRawValue']>): PolicyRule {
    return {
      code: rule.code.trim().toUpperCase(),
      name: rule.name.trim(),
      message: rule.message.trim(),
      stage: rule.stage,
      action: rule.action,
      requiredRole: rule.action === 'REQUIRE_ROLE' ? rule.requiredRole || null : null,
      conditions: rule.conditions.map((condition) => {
        const base = {
          variableCode: condition.variableCode,
          operator: condition.operator,
          groupIndex: condition.groupIndex,
          literalValue: null,
          referenceCode: null,
          multiplier: null,
          compareVariableCode: null,
        };
        // Texto y "está entre" solo admiten valor fijo, aunque el selector quedara en otra opción.
        const isText = this.variables().find((item) => item.code === condition.variableCode)?.dataType === 'TEXT';
        const kind = isText || condition.operator === 'BETWEEN' ? 'LITERAL' : condition.thresholdKind;
        if (kind === 'MINIMUM_WAGE_BASE') {
          return { ...base, referenceCode: 'MINIMUM_WAGE_BASE' as const, multiplier: condition.multiplier ?? 1 };
        }
        if (kind === 'VARIABLE') {
          return { ...base, compareVariableCode: condition.compareVariableCode, multiplier: condition.multiplier };
        }
        return { ...base, literalValue: condition.literalValue.trim() };
      }),
    };
  }

  private resetForm(rules: PolicyRule[]): void {
    this.rules.clear();
    rules.forEach((rule) => this.rules.push(this.ruleGroup(rule)));
    this.form.controls.changeReason.reset('');
  }

  private ruleGroup(rule: PolicyRule) {
    return this.formBuilder.nonNullable.group({
      code: [rule.code, [Validators.required, Validators.pattern(/^[A-Za-z0-9_]{3,40}$/)]],
      name: [rule.name, [Validators.required, Validators.maxLength(150)]],
      message: [rule.message, [Validators.required, Validators.maxLength(500)]],
      stage: this.formBuilder.nonNullable.control<RuleStage>(ruleStage(rule)),
      action: this.formBuilder.nonNullable.control<RuleAction>(rule.action),
      requiredRole: [rule.requiredRole ?? ''],
      conditions: this.formBuilder.array(rule.conditions.map((condition) => this.conditionGroup(condition))),
    });
  }

  private conditionGroup(condition: PolicyRuleCondition | null): ConditionForm {
    const kind: ThresholdKind = condition?.compareVariableCode
      ? 'VARIABLE'
      : condition?.referenceCode
        ? 'MINIMUM_WAGE_BASE'
        : 'LITERAL';
    return this.formBuilder.nonNullable.group({
      groupIndex: [condition?.groupIndex ?? 0, [Validators.min(0), Validators.max(9)]],
      variableCode: [condition?.variableCode ?? '', Validators.required],
      operator: this.formBuilder.nonNullable.control<RuleOperator>(condition?.operator ?? 'LT', Validators.required),
      thresholdKind: this.formBuilder.nonNullable.control<ThresholdKind>(kind),
      literalValue: [condition?.literalValue ?? '', Validators.maxLength(500)],
      compareVariableCode: [condition?.compareVariableCode ?? ''],
      multiplier: this.formBuilder.control<number | null>(
        condition?.multiplier ?? (kind === 'MINIMUM_WAGE_BASE' ? 1 : null),
        [Validators.min(0.0001), Validators.max(1000)],
      ),
    });
  }
}

/** Salario mínimo base activo del año en curso, como lo resuelve policies-service; null si no hay. */
export function currentMinimumWage(wages: MinimumWage[], year = new Date().getFullYear()): number | null {
  return wages.find((wage) => wage.status === 'ACTIVE' && wage.validYear === year)?.baseSalary ?? null;
}
