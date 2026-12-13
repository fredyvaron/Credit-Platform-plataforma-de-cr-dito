import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { CorrectCreditRequest, Credit } from '../models/models';
import { CopAmountDirective } from './cop-amount.directive';

/** Corrección del asesor tras una devolución por reglas: los datos se reenvían a una nueva evaluación. */
@Component({
  selector: 'app-correct-credit-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    CopAmountDirective,
  ],
  template: `
    <h2 mat-dialog-title>Corregir y reenviar solicitud #{{ credit.id }}</h2>
    <mat-dialog-content>
      @if (credit.riskReturnReason) {
        <p class="reason">{{ credit.riskReturnReason }}</p>
      }
      <p class="muted">
        Si el dato a corregir es la fecha de nacimiento o el tipo de cliente, solicítelo al gerente
        de riesgo antes de reenviar.
      </p>
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate class="grid">
        <mat-form-field appearance="outline">
          <mat-label>Monto solicitado</mat-label>
          <input matInput type="text" inputmode="decimal" appCopAmount formControlName="requestedAmount" required />
          @if (form.controls.requestedAmount.touched && form.controls.requestedAmount.invalid) {
            <mat-error>Ingrese un monto mayor que cero.</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Plazo en meses</mat-label>
          <input matInput type="number" min="1" max="120" formControlName="termMonths" required />
          @if (form.controls.termMonths.touched && form.controls.termMonths.invalid) {
            <mat-error>Ingrese un plazo entre 1 y 120 meses.</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Ingreso mensual</mat-label>
          <input matInput type="text" inputmode="decimal" appCopAmount formControlName="monthlyIncome" required />
          @if (form.controls.monthlyIncome.touched && form.controls.monthlyIncome.invalid) {
            <mat-error>Ingrese un ingreso mayor que cero.</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Otras obligaciones mensuales</mat-label>
          <input matInput type="text" inputmode="decimal" appCopAmount formControlName="otherMonthlyObligations" />
        </mat-form-field>
        <mat-form-field appearance="outline" class="full">
          <mat-label>Referencia del soporte de ingresos</mat-label>
          <input matInput formControlName="incomeProofReference" maxlength="255" />
        </mat-form-field>
        <mat-form-field appearance="outline" class="full">
          <mat-label>Motivo de la corrección</mat-label>
          <textarea matInput formControlName="reason" rows="3" maxlength="1000" required></textarea>
          @if (form.controls.reason.touched && form.controls.reason.invalid) {
            <mat-error>Explique qué dato se corrigió (hasta 1000 caracteres).</mat-error>
          }
        </mat-form-field>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" (click)="dialog.close(null)">Cancelar</button>
      <button mat-flat-button type="button" (click)="submit()">Reenviar a riesgo</button>
    </mat-dialog-actions>
  `,
  styles: `
    .grid {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: 4px 12px;
      margin-top: 8px;
    }
    .full {
      grid-column: 1 / -1;
    }
    .reason {
      font-weight: 500;
    }
    .muted {
      color: var(--ink-muted);
    }
  `,
})
export class CorrectCreditDialog {
  readonly credit = inject<Credit>(MAT_DIALOG_DATA);
  readonly dialog = inject(MatDialogRef<CorrectCreditDialog, CorrectCreditRequest | null>);
  private readonly formBuilder = inject(FormBuilder);

  readonly form = this.formBuilder.group({
    requestedAmount: [this.credit.requestedAmount as number | null, [Validators.required, Validators.min(0.01)]],
    termMonths: [this.credit.termMonths as number | null, [Validators.required, Validators.min(1), Validators.max(120)]],
    monthlyIncome: [this.credit.monthlyIncome, [Validators.required, Validators.min(0.01)]],
    otherMonthlyObligations: [this.credit.otherMonthlyObligations as number | null, [Validators.min(0)]],
    incomeProofReference: [this.credit.incomeProofReference ?? '', [Validators.maxLength(255)]],
    reason: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(1000)]],
  });

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const values = this.form.getRawValue();
    this.dialog.close({
      requestedAmount: values.requestedAmount,
      termMonths: values.termMonths,
      monthlyIncome: values.monthlyIncome,
      otherMonthlyObligations: values.otherMonthlyObligations,
      incomeProofReference: values.incomeProofReference?.trim() || null,
      reason: (values.reason ?? '').trim(),
    });
  }
}
