import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { formatDate } from '../format';
import { BUREAU_SOURCE_LABELS, RISK_RESULT_LABELS, RULE_ACTION_LABELS, RULE_OPERATOR_LABELS } from '../labels';
import { RiskEvaluationCondition, RiskEvaluationDetail } from '../models/models';

export interface FailedRuleGroup {
  code: string;
  name: string;
  message: string;
  /** Evaluaciones anteriores a las etapas no traen acción: eran devoluciones. */
  action: string;
  conditions: RiskEvaluationCondition[];
}

/** La copia fija trae una fila por condición; se agrupan por regla para no repetir su nombre. */
export function groupFailedConditions(conditions: RiskEvaluationCondition[]): FailedRuleGroup[] {
  const groups = new Map<string, FailedRuleGroup>();
  for (const condition of conditions) {
    const group = groups.get(condition.ruleCode) ?? {
      code: condition.ruleCode,
      name: condition.ruleName,
      message: condition.ruleMessage,
      action: condition.action ?? 'RETURN_FOR_CORRECTION',
      conditions: [],
    };
    group.conditions.push(condition);
    groups.set(condition.ruleCode, group);
  }
  return [...groups.values()];
}

/** Muestra la copia fija de la última evaluación automática: no se recalcula con la política vigente. */
@Component({
  selector: 'app-risk-evaluation-dialog',
  imports: [MatDialogModule, MatButtonModule],
  template: `
    <h2 mat-dialog-title>Detalle de evaluación #{{ detail.id }}</h2>
    <mat-dialog-content>
      <dl class="facts">
        <div>
          <dt>Resultado</dt>
          <dd>{{ resultLabels[detail.result] ?? detail.result }}</dd>
        </div>
        @if (detail.score != null) {
          <div>
            <dt>Puntaje del analista</dt>
            <dd>{{ detail.score }}</dd>
          </div>
        }
        <div>
          <dt>Score de buró</dt>
          <dd>
            {{ detail.bureauScore ?? '—' }}
            @if (detail.bureauSource) {
              <span class="badge" [class.simulated]="detail.bureauSource === 'SIMULATED'">
                {{ sourceLabels[detail.bureauSource] ?? detail.bureauSource }}
              </span>
            }
          </dd>
        </div>
        <div>
          <dt>Grupo de riesgo</dt>
          <dd>{{ detail.riskGroup ?? '—' }}</dd>
        </div>
        <div>
          <dt>Edad del solicitante</dt>
          <dd>{{ detail.applicantAge ?? 'No aplica' }}</dd>
        </div>
        <div>
          <dt>Política aplicada</dt>
          <dd>{{ detail.policyRevision ? 'Revisión ' + detail.policyRevision : 'Anterior a reglas' }}</dd>
        </div>
        <div>
          <dt>Evaluada</dt>
          <dd>{{ formatDate(detail.evaluatedAt) }}</dd>
        </div>
      </dl>

      <h3>Reglas que se dispararon</h3>
      @if (failedRules.length === 0) {
        <p class="muted">La solicitud no incumplió ninguna regla de la política.</p>
      } @else {
        <ul class="rules">
          @for (rule of failedRules; track rule.code) {
            <li>
              <strong>{{ rule.name }} · {{ actionLabels[rule.action] ?? rule.action }}</strong>
              <span>{{ rule.message }}</span>
              <span class="muted">Se cumplieron todas estas condiciones:</span>
              <ul>
                @for (condition of rule.conditions; track $index) {
                  <li>
                    {{ condition.variableLabel }}: {{ condition.actualValue ?? 'sin dato' }}
                    {{ operatorLabels[condition.operator] ?? condition.operator }}
                    {{ condition.threshold }}
                    @if (condition.referenceCode) {
                      <span class="muted">
                        ({{ condition.multiplier }} × salario mínimo {{ condition.referenceYear }})
                      </span>
                    }
                  </li>
                }
              </ul>
            </li>
          }
        </ul>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" mat-dialog-close>Cerrar</button>
    </mat-dialog-actions>
  `,
  styles: `
    .facts {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
      gap: 12px;
      margin: 0 0 16px;
    }
    dt {
      color: var(--ink-muted);
      font-size: 0.8rem;
    }
    dd {
      margin: 2px 0 0;
    }
    .badge {
      margin-left: 6px;
      padding: 1px 8px;
      border-radius: 999px;
      font-size: 0.75rem;
      border: 1px solid currentColor;
    }
    .badge.simulated {
      color: #9a5b00;
    }
    .rules {
      padding-left: 18px;
      display: grid;
      gap: 10px;
    }
    .rules li {
      display: grid;
      gap: 2px;
    }
    .muted {
      color: var(--ink-muted);
    }
  `,
})
export class RiskEvaluationDialog {
  readonly detail = inject<RiskEvaluationDetail>(MAT_DIALOG_DATA);
  readonly failedRules = groupFailedConditions(this.detail.failedConditions);
  readonly formatDate = formatDate;
  readonly resultLabels = RISK_RESULT_LABELS;
  readonly operatorLabels = RULE_OPERATOR_LABELS;
  readonly actionLabels = RULE_ACTION_LABELS;
  readonly sourceLabels = BUREAU_SOURCE_LABELS;
}
