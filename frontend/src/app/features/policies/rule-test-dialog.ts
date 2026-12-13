import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { apiErrorMessage } from '../../core/api-error';
import { RULE_OPERATOR_LABELS } from '../../core/labels';
import { PolicyRule, PolicyVariable, RuleTestResponse } from '../../core/models/models';
import { ruleTestInputs, ruleTestRequest } from '../../core/policy-rules';
import { RisksApi } from '../risks/risks-api.service';

export interface RuleTestDialogData {
  rule: PolicyRule;
  variables: PolicyVariable[];
  /** Salario mínimo base vigente; null si no hay uno activo para el año. */
  minimumWage: number | null;
}

/** Prueba una regla con datos escritos a mano. No consulta el buró ni guarda nada. */
@Component({
  selector: 'app-rule-test-dialog',
  imports: [FormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>Probar regla {{ data.rule.code }}</h2>
    <mat-dialog-content>
      <p>Escriba valores de ejemplo. Los vacíos se tratan como dato ausente: la condición no se cumple.</p>
      <div class="form-grid">
        @for (variable of inputs; track variable.code) {
          <mat-form-field appearance="outline">
            <mat-label>{{ variable.label }}</mat-label>
            <input matInput [name]="variable.code" [(ngModel)]="facts[variable.code]"
                   [attr.inputmode]="variable.dataType === 'NUMBER' ? 'decimal' : null" maxlength="100" />
            <mat-hint>{{ variable.code }}</mat-hint>
          </mat-form-field>
        }
      </div>
      @if (error(); as message) {
        <div class="error-state" role="alert">{{ message }}</div>
      }
      @if (result(); as outcome) {
        <div class="panel" role="status">
          <strong>{{ outcome.fired ? 'La regla se dispara' : 'La regla no se dispara' }}</strong>
          <ul>
            @for (condition of outcome.conditions; track $index) {
              <li>
                Grupo {{ condition.groupIndex + 1 }} · {{ condition.variableCode }}
                ({{ condition.actualValue ?? 'sin dato' }})
                {{ operatorLabels[condition.operator] ?? condition.operator }}
                {{ condition.threshold ?? 'sin dato' }}:
                <strong>{{ condition.matched ? 'se cumple' : 'no se cumple' }}</strong>
              </li>
            }
          </ul>
        </div>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close type="button">Cerrar</button>
      <button mat-flat-button color="primary" type="button" (click)="run()" [disabled]="running()">Probar</button>
    </mat-dialog-actions>
  `,
})
export class RuleTestDialog {
  readonly data = inject<RuleTestDialogData>(MAT_DIALOG_DATA);
  private readonly api = inject(RisksApi);

  readonly inputs = ruleTestInputs(this.data.rule, this.data.variables);
  readonly facts: Record<string, string> = {};
  readonly operatorLabels = RULE_OPERATOR_LABELS;
  readonly result = signal<RuleTestResponse | null>(null);
  readonly error = signal<string | null>(null);
  readonly running = signal(false);

  run(): void {
    this.error.set(null);
    this.result.set(null);
    let request;
    try {
      request = ruleTestRequest(this.data.rule, this.data.variables, this.data.minimumWage, this.facts);
    } catch (error: unknown) {
      this.error.set(error instanceof Error ? error.message : 'No se pudo preparar la prueba.');
      return;
    }
    this.running.set(true);
    this.api.testRule(request).subscribe({
      next: (response) => {
        this.running.set(false);
        this.result.set(response);
      },
      error: (error: unknown) => {
        this.running.set(false);
        this.error.set(apiErrorMessage(error));
      },
    });
  }
}
