import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { apiErrorMessage } from '../../core/api-error';
import { AuthSession } from '../../core/auth/auth-session.service';
import { canWritePolicies } from '../../core/capabilities';
import { RULE_STAGE_LABELS, VARIABLE_SOURCE_LABELS } from '../../core/labels';
import {
  PolicyVariable,
  PolicyVariableRequest,
  ReferenceAuditEvent,
  RuleStage,
} from '../../core/models/models';
import { PoliciesApi } from './policies-api.service';

/**
 * Catálogo de variables de las reglas. Los datos de la solicitud y los calculados por el sistema
 * los define desarrollo; aquí se crean fórmulas sobre ellos. Una variable que usa la política
 * vigente no cambia su fórmula ni se elimina: hay que quitarla antes de las reglas.
 */
@Component({
  selector: 'app-policy-variables',
  imports: [
    DatePipe,
    RouterLink,
    ReactiveFormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatProgressSpinnerModule,
    MatSelectModule,
    MatSnackBarModule,
  ],
  templateUrl: './policy-variables.html',
})
export class PolicyVariables implements OnInit {
  private readonly api = inject(PoliciesApi);
  private readonly formBuilder = inject(FormBuilder);
  private readonly snackBar = inject(MatSnackBar);
  private readonly auth = inject(AuthSession);

  readonly variables = signal<PolicyVariable[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly formError = signal<string | null>(null);
  readonly saving = signal(false);
  /** null: formulario cerrado; '': variable nueva; código: edición. */
  readonly editingCode = signal<string | null>(null);
  readonly audit = signal<{ code: string; events: ReferenceAuditEvent[] } | null>(null);
  readonly stages: RuleStage[] = ['ANALYSIS', 'APPROVAL', 'DISBURSEMENT'];
  readonly stageLabels = RULE_STAGE_LABELS;
  readonly sourceLabels = VARIABLE_SOURCE_LABELS;
  readonly canWrite = computed(() => {
    const session = this.auth.session();
    return session ? canWritePolicies(session) : false;
  });
  readonly editingVariable = computed(() =>
    this.variables().find((variable) => variable.code === this.editingCode()) ?? null,
  );
  /** En una variable nueva o derivada se editan fórmula y etapas. */
  readonly formulaEditable = computed(
    () => this.editingCode() === '' || this.editingVariable()?.sourceType === 'DERIVED',
  );
  readonly formulaCandidates = computed(() =>
    this.variables().filter(
      (variable) => variable.sourceType !== 'DERIVED' && variable.dataType === 'NUMBER' && variable.status === 'ACTIVE',
    ),
  );

  readonly form = this.formBuilder.nonNullable.group({
    code: ['', [Validators.required, Validators.pattern(/^[A-Z][A-Z0-9_]{2,39}$/)]],
    label: ['', [Validators.required, Validators.maxLength(150)]],
    expression: ['', Validators.maxLength(1000)],
    stages: this.formBuilder.nonNullable.control<RuleStage[]>(['ANALYSIS'], Validators.required),
    description: ['', Validators.maxLength(500)],
    status: this.formBuilder.nonNullable.control<'ACTIVE' | 'INACTIVE'>('ACTIVE'),
    changeReason: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(1000)]],
  });

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api.variables().subscribe({
      next: (variables) => {
        this.variables.set(variables);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error));
        this.loading.set(false);
      },
    });
  }

  stageNames(variable: PolicyVariable): string {
    return variable.stages.map((stage) => this.stageLabels[stage] ?? stage).join(', ');
  }

  startCreate(): void {
    this.formError.set(null);
    this.form.reset({ code: '', label: '', expression: '', stages: ['ANALYSIS'], description: '', status: 'ACTIVE', changeReason: '' });
    this.form.controls.code.enable();
    this.editingCode.set('');
  }

  startEdit(variable: PolicyVariable): void {
    this.formError.set(null);
    this.form.reset({
      code: variable.code,
      label: variable.label,
      expression: variable.expression ?? '',
      stages: [...variable.stages],
      description: variable.description ?? '',
      status: variable.status,
      changeReason: '',
    });
    this.form.controls.code.disable();
    this.editingCode.set(variable.code);
  }

  cancel(): void {
    this.editingCode.set(null);
    this.formError.set(null);
  }

  /** Agrega el código de una variable al final de la fórmula. */
  insert(code: string): void {
    const current = this.form.controls.expression.value.trim();
    this.form.controls.expression.setValue(current ? `${current} ${code}` : code);
  }

  save(): void {
    this.formError.set(null);
    if (this.form.invalid || (this.formulaEditable() && !this.form.controls.expression.value.trim())) {
      this.form.markAllAsTouched();
      this.formError.set('Revise el formulario: código, nombre, etapas, motivo y, en una fórmula, la expresión.');
      return;
    }
    const value = this.form.getRawValue();
    const request: PolicyVariableRequest = {
      code: value.code,
      label: value.label.trim(),
      expression: this.formulaEditable() ? value.expression.trim() : null,
      stages: value.stages,
      description: value.description.trim() || null,
      status: value.status,
      changeReason: value.changeReason.trim(),
    };
    const creating = this.editingCode() === '';
    this.saving.set(true);
    (creating ? this.api.createVariable(request) : this.api.updateVariable(request)).subscribe({
      next: () => {
        this.saving.set(false);
        this.editingCode.set(null);
        this.snackBar.open(creating ? 'Variable creada.' : 'Variable actualizada.', 'Cerrar', { duration: 3500 });
        this.load();
      },
      error: (error: unknown) => {
        this.saving.set(false);
        this.formError.set(apiErrorMessage(error));
      },
    });
  }

  remove(variable: PolicyVariable): void {
    const reason = window.prompt(`Motivo para eliminar ${variable.code}:`)?.trim();
    if (!reason) {
      return;
    }
    this.api.deleteVariable(variable.code, reason).subscribe({
      next: (deactivated) => {
        this.snackBar.open(
          deactivated
            ? 'Una versión anterior de la política la usó: quedó inactiva en lugar de eliminarse.'
            : 'Variable eliminada.',
          'Cerrar',
          { duration: 5000 },
        );
        this.load();
      },
      error: (error: unknown) => this.snackBar.open(apiErrorMessage(error), 'Cerrar', { duration: 6000 }),
    });
  }

  showAudit(code: string): void {
    this.api.variableAudit(code).subscribe({
      next: (events) => this.audit.set({ code, events }),
      error: (error: unknown) => this.snackBar.open(apiErrorMessage(error), 'Cerrar', { duration: 5000 }),
    });
  }
}
