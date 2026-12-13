import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormArray, FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { apiErrorMessage } from '../../core/api-error';
import { AuthSession } from '../../core/auth/auth-session.service';
import { canWritePolicies } from '../../core/capabilities';
import { formatMoney } from '../../core/format';
import { CopAmountDirective } from '../../core/ui/cop-amount.directive';
import {
  MinimumWage,
  ReferenceAuditEvent,
  RiskGroup,
  RiskGroupDecision,
  RiskLevel,
} from '../../core/models/models';
import { PoliciesApi } from './policies-api.service';

/** Salarios mínimos por año y grupos de riesgo por rango de puntaje: datos que usan las reglas. */
@Component({
  selector: 'app-reference-data',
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
    CopAmountDirective,
  ],
  templateUrl: './reference-data.html',
})
export class ReferenceData implements OnInit {
  private readonly api = inject(PoliciesApi);
  private readonly formBuilder = inject(FormBuilder);
  private readonly snackBar = inject(MatSnackBar);
  private readonly auth = inject(AuthSession);

  readonly wages = signal<MinimumWage[]>([]);
  readonly groups = signal<RiskGroup[]>([]);
  readonly groupAudit = signal<ReferenceAuditEvent[]>([]);
  readonly wageAudit = signal<{ year: number; events: ReferenceAuditEvent[] } | null>(null);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly formError = signal<string | null>(null);
  readonly saving = signal(false);
  readonly editingYear = signal<number | null>(null);
  readonly formatMoney = formatMoney;
  readonly riskLevels: { value: RiskLevel; label: string }[] = [
    { value: 'LOW', label: 'Bajo' },
    { value: 'MEDIUM', label: 'Medio' },
    { value: 'HIGH', label: 'Alto' },
  ];
  readonly decisions: { value: RiskGroupDecision; label: string }[] = [
    { value: 'STANDARD_FLOW', label: 'Flujo normal' },
    { value: 'MANUAL_REVIEW', label: 'Revisión manual' },
    { value: 'REJECT', label: 'Rechazo' },
  ];
  readonly canWrite = computed(() => {
    const session = this.auth.session();
    return session ? canWritePolicies(session) : false;
  });

  readonly wageForm = this.formBuilder.group({
    validYear: [new Date().getFullYear() as number | null, [Validators.required, Validators.min(2000), Validators.max(2100)]],
    status: ['ACTIVE' as 'ACTIVE' | 'INACTIVE', Validators.required],
    baseSalary: [null as number | null, [Validators.required, Validators.min(0.01)]],
    salaryWithTransport: [null as number | null, [Validators.required, Validators.min(0.01)]],
    changeReason: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(1000)]],
  });

  readonly groupsForm = this.formBuilder.nonNullable.group({
    groups: this.formBuilder.array<ReturnType<ReferenceData['groupRow']>>([]),
    changeReason: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(1000)]],
  });

  get groupRows(): FormArray<ReturnType<ReferenceData['groupRow']>> {
    return this.groupsForm.controls.groups;
  }

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    forkJoin({ wages: this.api.minimumWages(), groups: this.api.riskGroups() }).subscribe({
      next: ({ wages, groups }) => {
        this.wages.set([...wages].sort((a, b) => b.validYear - a.validYear));
        this.setGroups(groups);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error));
        this.loading.set(false);
      },
    });
    this.api.riskGroupAudit().subscribe({
      next: (events) => this.groupAudit.set(events),
      error: () => this.groupAudit.set([]),
    });
  }

  editWage(wage: MinimumWage): void {
    this.editingYear.set(wage.validYear);
    this.wageForm.reset({
      validYear: wage.validYear,
      status: wage.status,
      baseSalary: wage.baseSalary,
      salaryWithTransport: wage.salaryWithTransport,
      changeReason: '',
    });
    this.wageForm.controls.validYear.disable();
  }

  newWage(): void {
    this.editingYear.set(null);
    this.wageForm.reset({ validYear: new Date().getFullYear(), status: 'ACTIVE', changeReason: '' });
    this.wageForm.controls.validYear.enable();
  }

  saveWage(): void {
    this.formError.set(null);
    const values = this.wageForm.getRawValue();
    if (this.wageForm.invalid || (values.salaryWithTransport ?? 0) < (values.baseSalary ?? 0)) {
      this.wageForm.markAllAsTouched();
      this.formError.set('Revise los valores: el salario con auxilio no puede ser menor que el salario base.');
      return;
    }
    const request = {
      validYear: values.validYear!,
      status: values.status!,
      baseSalary: values.baseSalary!,
      salaryWithTransport: values.salaryWithTransport!,
      changeReason: values.changeReason!.trim(),
    };
    this.saving.set(true);
    const call = this.editingYear() === null
      ? this.api.createMinimumWage(request)
      : this.api.updateMinimumWage(request);
    call.subscribe({
      next: () => {
        this.saving.set(false);
        this.snackBar.open('Salario mínimo guardado y auditado.', 'Cerrar', { duration: 3500 });
        this.newWage();
        this.load();
      },
      error: (error: unknown) => {
        this.saving.set(false);
        this.formError.set(apiErrorMessage(error));
      },
    });
  }

  showWageAudit(year: number): void {
    this.api.minimumWageAudit(year).subscribe({
      next: (events) => this.wageAudit.set({ year, events }),
      error: (error: unknown) => this.formError.set(apiErrorMessage(error)),
    });
  }

  addGroup(): void {
    this.groupRows.push(
      this.groupRow({ code: '', name: '', minScore: 0, maxScore: 0, riskLevel: 'HIGH', decision: 'MANUAL_REVIEW' }),
    );
  }

  removeGroup(index: number): void {
    this.groupRows.removeAt(index);
  }

  saveGroups(): void {
    this.formError.set(null);
    if (this.groupsForm.invalid || this.groupRows.length === 0) {
      this.groupsForm.markAllAsTouched();
      this.formError.set('Revise los grupos y el motivo del cambio.');
      return;
    }
    const values = this.groupsForm.getRawValue();
    this.saving.set(true);
    this.api
      .replaceRiskGroups({
        groups: values.groups.map((group) => ({
          code: group.code.trim().toUpperCase(),
          name: group.name.trim(),
          minScore: group.minScore,
          maxScore: group.maxScore,
          riskLevel: group.riskLevel,
          decision: group.decision,
        })),
        changeReason: values.changeReason.trim(),
      })
      .subscribe({
        next: (groups) => {
          this.saving.set(false);
          this.groupsForm.controls.changeReason.reset('');
          this.snackBar.open('Grupos de riesgo actualizados y auditados.', 'Cerrar', { duration: 3500 });
          this.setGroups(groups);
          this.load();
        },
        error: (error: unknown) => {
          this.saving.set(false);
          this.formError.set(apiErrorMessage(error));
        },
      });
  }

  private setGroups(groups: RiskGroup[]): void {
    this.groups.set(groups);
    this.groupRows.clear();
    groups
      .filter((group) => group.status === 'ACTIVE')
      .forEach((group) => this.groupRows.push(this.groupRow(group)));
    if (!this.canWrite()) {
      this.groupsForm.disable();
    }
  }

  private groupRow(group: {
    code: string;
    name: string;
    minScore: number;
    maxScore: number;
    riskLevel: RiskLevel;
    decision: RiskGroupDecision;
  }) {
    return this.formBuilder.nonNullable.group({
      code: [group.code, [Validators.required, Validators.pattern(/^GR\d{1,2}$/)]],
      name: [group.name, [Validators.required, Validators.maxLength(100)]],
      minScore: [group.minScore, [Validators.required, Validators.min(0), Validators.max(999)]],
      maxScore: [group.maxScore, [Validators.required, Validators.min(0), Validators.max(999)]],
      riskLevel: this.formBuilder.nonNullable.control<RiskLevel>(group.riskLevel, Validators.required),
      decision: this.formBuilder.nonNullable.control<RiskGroupDecision>(group.decision, Validators.required),
    });
  }
}
