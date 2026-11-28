import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import {
  AbstractControl,
  FormArray,
  FormBuilder,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { Router, RouterLink } from '@angular/router';
import { apiErrorMessage } from '../../core/api-error';
import { formatMoney } from '../../core/format';
import { AMORTIZATION_METHOD_LABELS } from '../../core/labels';
import { CopAmountDirective } from '../../core/ui/cop-amount.directive';
import {
  AmortizationMethod,
  ApprovalRule,
  PolicyRequest,
  RiskLevel,
} from '../../core/models/models';
import { PoliciesApi } from './policies-api.service';

type RequiredRole = ApprovalRule['requiredRole'];

interface RuleControls {
  id: FormControl<number>;
  minAmount: FormControl<number | null>;
  maxAmount: FormControl<number | null>;
  officeCode: FormControl<string>;
  officeRiskLevel: FormControl<RiskLevel | null>;
  clientRiskLevel: FormControl<RiskLevel | null>;
  requiredRole: FormControl<RequiredRole>;
  officeScoped: FormControl<boolean>;
  priority: FormControl<number>;
  active: FormControl<boolean>;
}

interface PolicyControls {
  policyName: FormControl<string>;
  minScore: FormControl<number>;
  maxAmountAutoApprove: FormControl<number>;
  lowRiskMinScore: FormControl<number>;
  mediumRiskMinScore: FormControl<number>;
  defaultAmortizationMethod: FormControl<AmortizationMethod>;
  lowRiskAnnualRate: FormControl<number>;
  mediumRiskAnnualRate: FormControl<number>;
  highRiskAnnualRate: FormControl<number>;
  minimumMonthlyIncome: FormControl<number>;
  maxPaymentToIncomeRatio: FormControl<number>;
  maxDebtToIncomeRatio: FormControl<number>;
  requireCodebtorBelowMinimumIncome: FormControl<boolean>;
  changeReason: FormControl<string>;
  approvalRules: FormArray<FormGroup<RuleControls>>;
}

const thresholdsValidator: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const minScore = Number(control.get('minScore')?.value ?? 0);
  const medium = Number(control.get('mediumRiskMinScore')?.value ?? 0);
  const low = Number(control.get('lowRiskMinScore')?.value ?? 0);
  return low < medium || medium < minScore ? { thresholds: true } : null;
};

const amountRangeValidator: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const min = control.get('minAmount')?.value as number | null;
  const max = control.get('maxAmount')?.value as number | null;
  return min !== null && max !== null && max < min ? { amountRange: true } : null;
};

@Component({
  selector: 'app-policy-form',
  imports: [
    RouterLink,
    ReactiveFormsModule,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatProgressSpinnerModule,
    MatSnackBarModule,
    CopAmountDirective,
  ],
  templateUrl: './policy-form.html',
  styleUrl: './policy-form.scss',
})
export class PolicyForm implements OnInit {
  private readonly policiesApi = inject(PoliciesApi);
  private readonly router = inject(Router);
  private readonly snackBar = inject(MatSnackBar);
  private readonly formBuilder = inject(FormBuilder);

  readonly isNew = signal(true);
  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly loadError = signal<string | null>(null);
  readonly formError = signal<string | null>(null);
  readonly formatMoney = formatMoney;
  readonly riskLevels: RiskLevel[] = ['LOW', 'MEDIUM', 'HIGH'];
  readonly amortizationMethods: AmortizationMethod[] = ['FRENCH', 'GERMAN', 'AMERICAN'];
  readonly amortizationMethodLabels = AMORTIZATION_METHOD_LABELS;
  readonly roles: RequiredRole[] = ['ANALISTA_RIESGOS', 'GERENTE_SUCURSAL', 'GERENTE_RIESGO'];

  readonly form: FormGroup<PolicyControls> = this.formBuilder.group<PolicyControls>(
    {
      policyName: this.formBuilder.nonNullable.control('', [
        Validators.required,
        Validators.maxLength(255),
      ]),
      minScore: this.formBuilder.nonNullable.control(0, [
        Validators.required,
        Validators.min(0),
        Validators.max(100),
      ]),
      maxAmountAutoApprove: this.formBuilder.nonNullable.control(0, [
        Validators.required,
        Validators.min(0),
      ]),
      lowRiskMinScore: this.formBuilder.nonNullable.control(80, [
        Validators.required,
        Validators.min(0),
        Validators.max(100),
      ]),
      mediumRiskMinScore: this.formBuilder.nonNullable.control(60, [
        Validators.required,
        Validators.min(0),
        Validators.max(100),
      ]),
      defaultAmortizationMethod: this.formBuilder.nonNullable.control<AmortizationMethod>('FRENCH'),
      lowRiskAnnualRate: this.formBuilder.nonNullable.control(12, [
        Validators.required,
        Validators.min(0),
        Validators.max(100),
      ]),
      mediumRiskAnnualRate: this.formBuilder.nonNullable.control(18, [
        Validators.required,
        Validators.min(0),
        Validators.max(100),
      ]),
      highRiskAnnualRate: this.formBuilder.nonNullable.control(24, [
        Validators.required,
        Validators.min(0),
        Validators.max(100),
      ]),
      minimumMonthlyIncome: this.formBuilder.nonNullable.control(1750905, [
        Validators.required,
        Validators.min(0.01),
      ]),
      maxPaymentToIncomeRatio: this.formBuilder.nonNullable.control(30, [
        Validators.required,
        Validators.min(0.01),
        Validators.max(100),
      ]),
      maxDebtToIncomeRatio: this.formBuilder.nonNullable.control(40, [
        Validators.required,
        Validators.min(0.01),
        Validators.max(100),
      ]),
      requireCodebtorBelowMinimumIncome: this.formBuilder.nonNullable.control(true),
      changeReason: this.formBuilder.nonNullable.control('', [
        Validators.required,
        Validators.maxLength(1000),
      ]),
      approvalRules: this.formBuilder.array<FormGroup<RuleControls>>([]),
    },
    { validators: thresholdsValidator },
  );

  get rules(): FormArray<FormGroup<RuleControls>> {
    return this.form.controls.approvalRules;
  }

  ngOnInit(): void {
    this.loadCurrent();
  }

  addRule(): void {
    this.rules.push(this.createRule());
  }

  removeRule(index: number): void {
    this.rules.removeAt(index);
  }

  submit(): void {
    this.formError.set(null);
    if (this.form.invalid || this.rules.length === 0) {
      this.form.markAllAsTouched();
      this.formError.set(
        this.rules.length === 0
          ? 'Agregue al menos una regla de aprobación.'
          : 'Revise los campos, el motivo y los umbrales marcados.',
      );
      return;
    }

    const values = this.form.getRawValue();
    const request: PolicyRequest = {
      policyName: values.policyName.trim(),
      minScore: values.minScore,
      maxAmountAutoApprove: values.maxAmountAutoApprove,
      lowRiskMinScore: values.lowRiskMinScore,
      mediumRiskMinScore: values.mediumRiskMinScore,
      defaultAmortizationMethod: values.defaultAmortizationMethod,
      lowRiskAnnualRate: values.lowRiskAnnualRate,
      mediumRiskAnnualRate: values.mediumRiskAnnualRate,
      highRiskAnnualRate: values.highRiskAnnualRate,
      minimumMonthlyIncome: values.minimumMonthlyIncome,
      maxPaymentToIncomeRatio: values.maxPaymentToIncomeRatio,
      maxDebtToIncomeRatio: values.maxDebtToIncomeRatio,
      requireCodebtorBelowMinimumIncome: values.requireCodebtorBelowMinimumIncome,
      changeReason: values.changeReason.trim(),
      approvalRules: values.approvalRules.map((rule) => ({
        minAmount: rule.minAmount ?? 0,
        maxAmount: rule.maxAmount,
        officeCode: rule.officeCode.trim() || null,
        officeRiskLevel: rule.officeRiskLevel,
        clientRiskLevel: rule.clientRiskLevel,
        requiredRole: rule.requiredRole,
        officeScoped: rule.officeScoped,
        priority: rule.priority,
        active: rule.active,
      })),
    };

    this.saving.set(true);
    this.policiesApi.saveCurrent(request).subscribe({
      next: () => {
        this.saving.set(false);
        this.snackBar.open(
          this.isNew() ? 'Política vigente creada.' : 'Política vigente actualizada.',
          'Cerrar',
          { duration: 4000 },
        );
        void this.router.navigate(['/policies']);
      },
      error: (error: unknown) => {
        this.saving.set(false);
        this.formError.set(apiErrorMessage(error));
      },
    });
  }

  private loadCurrent(): void {
    this.loading.set(true);
    this.loadError.set(null);
    this.policiesApi.current().subscribe({
      next: (policy) => {
        this.isNew.set(false);
        this.form.patchValue({
          policyName: policy.policyName,
          minScore: policy.minScore,
          maxAmountAutoApprove: policy.maxAmountAutoApprove,
          lowRiskMinScore: policy.lowRiskMinScore ?? 80,
          mediumRiskMinScore: policy.mediumRiskMinScore ?? 60,
          defaultAmortizationMethod: policy.defaultAmortizationMethod ?? 'FRENCH',
          lowRiskAnnualRate: policy.lowRiskAnnualRate ?? 12,
          mediumRiskAnnualRate: policy.mediumRiskAnnualRate ?? 18,
          highRiskAnnualRate: policy.highRiskAnnualRate ?? 24,
          minimumMonthlyIncome: policy.minimumMonthlyIncome ?? 1750905,
          maxPaymentToIncomeRatio: policy.maxPaymentToIncomeRatio ?? 30,
          maxDebtToIncomeRatio: policy.maxDebtToIncomeRatio ?? 40,
          requireCodebtorBelowMinimumIncome: policy.requireCodebtorBelowMinimumIncome ?? true,
        });
        this.rules.clear();
        policy.approvalRules.forEach((rule) => {
          this.rules.push(this.createRule(rule));
        });
        if (this.rules.length === 0) {
          this.addCatchAllRule();
        }
        this.loading.set(false);
      },
      error: (error: unknown) => {
        if (error instanceof HttpErrorResponse && error.status === 404) {
          this.isNew.set(true);
          this.rules.clear();
          this.addCatchAllRule();
          this.loading.set(false);
          return;
        }
        this.loadError.set(apiErrorMessage(error));
        this.loading.set(false);
      },
    });
  }

  private addCatchAllRule(): void {
    this.rules.push(
      this.createRule({
        minAmount: 0,
        maxAmount: null,
        officeCode: null,
        officeRiskLevel: null,
        clientRiskLevel: null,
        requiredRole: 'GERENTE_RIESGO',
        officeScoped: false,
        priority: 0,
        active: true,
      }),
    );
  }

  private createRule(rule?: Partial<ApprovalRule>): FormGroup<RuleControls> {
    return this.formBuilder.group<RuleControls>(
      {
        id: this.formBuilder.nonNullable.control(rule?.id ?? 0),
        minAmount: this.formBuilder.control<number | null>(rule?.minAmount ?? 0, [
          Validators.required,
          Validators.min(0),
        ]),
        maxAmount: this.formBuilder.control<number | null>(rule?.maxAmount ?? null, [
          Validators.min(0),
        ]),
        officeCode: this.formBuilder.nonNullable.control(rule?.officeCode ?? '', [
          Validators.maxLength(50),
        ]),
        officeRiskLevel: this.formBuilder.control<RiskLevel | null>(rule?.officeRiskLevel ?? null),
        clientRiskLevel: this.formBuilder.control<RiskLevel | null>(rule?.clientRiskLevel ?? null),
        requiredRole: this.formBuilder.nonNullable.control<RequiredRole>(
          rule?.requiredRole ?? 'ANALISTA_RIESGOS',
        ),
        officeScoped: this.formBuilder.nonNullable.control(rule?.officeScoped ?? false),
        priority: this.formBuilder.nonNullable.control(rule?.priority ?? 0, [
          Validators.required,
          Validators.min(0),
        ]),
        active: this.formBuilder.nonNullable.control(rule?.active ?? true),
      },
      { validators: amountRangeValidator },
    );
  }
}
