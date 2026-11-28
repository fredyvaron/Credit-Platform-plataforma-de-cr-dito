import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { CoDebtorRequest } from '../models/models';
import { CopAmountDirective } from './cop-amount.directive';

export interface CoDebtorDialogData {
  creditId: number;
  applicantName?: string;
}

@Component({
  selector: 'app-co-debtor-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
    CopAmountDirective,
  ],
  template: `
    <h2 mat-dialog-title>Registrar codeudor</h2>
    <mat-dialog-content>
      <p>
        Los datos del codeudor se suman a los del solicitante para evaluar nuevamente la capacidad
        de pago de la solicitud #{{ data.creditId }}.
      </p>
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <div class="dialog-grid">
          <mat-form-field appearance="outline">
            <mat-label>Nombre completo del codeudor</mat-label>
            <input matInput formControlName="fullName" maxlength="150" required />
            @if (form.controls.fullName.touched && form.controls.fullName.invalid) {
              <mat-error>Ingrese el nombre del codeudor (máximo 150 caracteres).</mat-error>
            }
          </mat-form-field>

          <mat-form-field appearance="outline">
            <mat-label>Documento del codeudor</mat-label>
            <input matInput formControlName="documentNumber" maxlength="50" required />
            @if (form.controls.documentNumber.touched && form.controls.documentNumber.invalid) {
              <mat-error>Ingrese el documento del codeudor (máximo 50 caracteres).</mat-error>
            }
          </mat-form-field>

          <mat-form-field appearance="outline">
            <mat-label>Ingreso mensual del codeudor</mat-label>
            <input
              matInput
              type="text"
              inputmode="decimal"
              appCopAmount
              formControlName="monthlyIncome"
              required
            />
            @if (form.controls.monthlyIncome.touched && form.controls.monthlyIncome.invalid) {
              <mat-error>Ingrese un ingreso mayor que cero.</mat-error>
            }
          </mat-form-field>

          <mat-form-field appearance="outline">
            <mat-label>Otras obligaciones mensuales</mat-label>
            <input
              matInput
              type="text"
              inputmode="decimal"
              appCopAmount
              formControlName="otherMonthlyObligations"
              required
            />
            @if (
              form.controls.otherMonthlyObligations.touched &&
              form.controls.otherMonthlyObligations.invalid
            ) {
              <mat-error>Las obligaciones no pueden ser negativas.</mat-error>
            }
          </mat-form-field>

          <mat-form-field appearance="outline" class="full-width">
            <mat-label>Soporte de ingresos del codeudor</mat-label>
            <input
              matInput
              formControlName="incomeProofReference"
              maxlength="255"
              placeholder="Ej. expediente/2026/codeudor-ingresos.pdf"
              required
            />
            <mat-hint>
              En esta fase se registra la referencia; la carga del documento se implementa en una
              fase posterior.
            </mat-hint>
            @if (
              form.controls.incomeProofReference.touched &&
              form.controls.incomeProofReference.invalid
            ) {
              <mat-error>Ingrese una referencia de hasta 255 caracteres.</mat-error>
            }
          </mat-form-field>
        </div>

        <div class="checkbox-list">
          <mat-checkbox formControlName="consent">
            El codeudor autoriza expresamente la evaluación de su capacidad de pago
          </mat-checkbox>
          <mat-checkbox formControlName="pep">
            El codeudor es persona expuesta políticamente (PEP)
          </mat-checkbox>
          <mat-checkbox formControlName="foreignTaxResident">
            El codeudor es residente fiscal o declara cuentas en el exterior
          </mat-checkbox>
        </div>

        @if (form.controls.consent.touched && form.controls.consent.invalid) {
          <p class="field-error">El consentimiento del codeudor es obligatorio.</p>
        }

        <p class="note">
          Marcar PEP o residente fiscal no rechaza la solicitud: activa la revisión del oficial de
          cumplimiento antes de la aprobación.
        </p>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" (click)="dialog.close()">Cancelar</button>
      <button mat-flat-button color="primary" type="button" (click)="submit()">
        Registrar codeudor
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    p {
      color: var(--ink-muted);
      line-height: 1.55;
    }

    .dialog-grid {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: 0 16px;
      margin-top: 8px;
    }

    .full-width {
      grid-column: 1 / -1;
      width: 100%;
    }

    .checkbox-list {
      display: grid;
      gap: 4px;
      margin: 4px 0 8px;
    }

    .field-error {
      margin: 0 0 8px;
      color: var(--danger);
      font-size: 0.78rem;
    }

    .note {
      margin: 0 0 4px;
      font-size: 0.78rem;
    }

    @media (max-width: 600px) {
      .dialog-grid {
        grid-template-columns: 1fr;
      }
    }
  `,
})
export class CoDebtorDialog {
  readonly data = inject<CoDebtorDialogData>(MAT_DIALOG_DATA);
  readonly dialog = inject(MatDialogRef<CoDebtorDialog, CoDebtorRequest>);
  private readonly formBuilder = inject(FormBuilder);

  readonly form = this.formBuilder.group({
    fullName: this.formBuilder.control<string | null>('', [
      Validators.required,
      Validators.maxLength(150),
    ]),
    documentNumber: this.formBuilder.control<string | null>('', [
      Validators.required,
      Validators.maxLength(50),
    ]),
    monthlyIncome: this.formBuilder.control<number | null>(null, [
      Validators.required,
      Validators.min(0.01),
    ]),
    otherMonthlyObligations: this.formBuilder.control<number | null>(0, [
      Validators.required,
      Validators.min(0),
    ]),
    incomeProofReference: this.formBuilder.control<string | null>('', [
      Validators.required,
      Validators.maxLength(255),
    ]),
    consent: this.formBuilder.control<boolean>(false, [Validators.requiredTrue]),
    pep: this.formBuilder.control<boolean>(false),
    foreignTaxResident: this.formBuilder.control<boolean>(false),
  });

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const values = this.form.getRawValue();
    if (values.monthlyIncome === null || values.otherMonthlyObligations === null) {
      this.form.markAllAsTouched();
      return;
    }
    this.dialog.close({
      fullName: (values.fullName ?? '').trim(),
      documentNumber: (values.documentNumber ?? '').trim(),
      monthlyIncome: values.monthlyIncome,
      otherMonthlyObligations: values.otherMonthlyObligations,
      incomeProofReference: (values.incomeProofReference ?? '').trim(),
      consent: values.consent ?? false,
      pep: values.pep ?? false,
      foreignTaxResident: values.foreignTaxResident ?? false,
    });
  }
}
