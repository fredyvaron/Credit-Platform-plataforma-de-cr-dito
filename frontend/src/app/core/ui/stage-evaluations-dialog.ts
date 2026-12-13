import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { formatDate } from '../format';
import {
  ROLE_LABELS,
  RULE_ACTION_LABELS,
  RULE_OPERATOR_LABELS,
  RULE_STAGE_LABELS,
  STAGE_OUTCOME_LABELS,
} from '../labels';
import { StageEvaluation } from '../models/models';

/** Historial de las reglas de aprobación y desembolso evaluadas en cada intento. */
@Component({
  selector: 'app-stage-evaluations-dialog',
  imports: [MatDialogModule, MatButtonModule],
  template: `
    <h2 mat-dialog-title>Reglas de aprobación y desembolso</h2>
    <mat-dialog-content>
      @for (evaluation of evaluations; track evaluation.id) {
        <section class="evaluation">
          <h3>
            {{ stageLabels[evaluation.stage] ?? evaluation.stage }} ·
            {{ outcomeLabels[evaluation.outcome] ?? evaluation.outcome }}
            @if (evaluation.requiredRoles.length) {
              ({{ roleNames(evaluation.requiredRoles) }})
            }
          </h3>
          <p class="muted">
            {{ formatDate(evaluation.evaluatedAt) }} · {{ evaluation.requestedBy }}
            ({{ roleLabels[evaluation.requestedRole] ?? evaluation.requestedRole }}) ·
            política revisión {{ evaluation.policyRevision ?? '—' }} · grupo {{ evaluation.riskGroup ?? '—' }}
          </p>
          @if (evaluation.firedConditions.length === 0) {
            <p>Ninguna regla de la etapa se disparó.</p>
          } @else {
            <ul>
              @for (condition of evaluation.firedConditions; track $index) {
                <li>
                  <strong>{{ condition.ruleName }}</strong> ·
                  {{ actionLabels[condition.action] ?? condition.action }}:
                  {{ condition.variableLabel }} ({{ condition.actualValue ?? 'sin dato' }})
                  {{ operatorLabels[condition.operator] ?? condition.operator }} {{ condition.threshold }}
                  <div class="muted">{{ condition.ruleMessage }}</div>
                </li>
              }
            </ul>
          }
        </section>
      } @empty {
        <p>Aún no se han evaluado reglas de aprobación ni de desembolso.</p>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" mat-dialog-close>Cerrar</button>
    </mat-dialog-actions>
  `,
  styles: `
    .evaluation + .evaluation {
      border-top: 1px solid var(--line, #ddd);
      margin-top: 12px;
      padding-top: 12px;
    }
    .muted {
      color: var(--ink-muted);
    }
  `,
})
export class StageEvaluationsDialog {
  readonly evaluations = inject<StageEvaluation[]>(MAT_DIALOG_DATA);
  readonly formatDate = formatDate;
  readonly stageLabels = RULE_STAGE_LABELS;
  readonly outcomeLabels = STAGE_OUTCOME_LABELS;
  readonly actionLabels = RULE_ACTION_LABELS;
  readonly operatorLabels = RULE_OPERATOR_LABELS;
  readonly roleLabels: Record<string, string> = ROLE_LABELS;

  roleNames(roles: string[]): string {
    return roles.map((role) => this.roleLabels[role] ?? role).join(' o ');
  }
}
