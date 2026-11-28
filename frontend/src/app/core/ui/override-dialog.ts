import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

export interface OverrideDialogData {
  requiredRole: string;
  requiredOffice: string;
}

@Component({
  selector: 'app-override-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
  ],
  template: `
    <h2 mat-dialog-title>Anular regla de aprobación</h2>
    <mat-dialog-content>
      <p>
        La regla exige <strong>{{ data.requiredRole }}</strong> para la oficina
        <strong>{{ data.requiredOffice }}</strong
        >. Como GERENTE_RIESGO puede anularla, pero debe registrar un motivo auditable.
      </p>
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <mat-form-field appearance="outline" class="full-width">
          <mat-label>Motivo de la anulación</mat-label>
          <textarea matInput formControlName="reason" rows="4" maxlength="500" required></textarea>
          <mat-hint align="end">{{ form.controls.reason.value.length }}/500</mat-hint>
          @if (form.controls.reason.touched && form.controls.reason.invalid) {
            <mat-error>Ingrese un motivo de hasta 500 caracteres.</mat-error>
          }
        </mat-form-field>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" (click)="dialog.close(null)">Cancelar</button>
      <button mat-flat-button color="warn" type="button" (click)="submit()">
        Aprobar con anulación
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    p {
      color: #4f6268;
      line-height: 1.55;
    }

    .full-width {
      width: 100%;
      margin-top: 10px;
    }
  `,
})
export class OverrideDialog {
  readonly data = inject<OverrideDialogData>(MAT_DIALOG_DATA);
  readonly dialog = inject(MatDialogRef<OverrideDialog, string | null>);
  private readonly formBuilder = inject(FormBuilder);

  readonly form = this.formBuilder.nonNullable.group({
    reason: ['', [Validators.required, Validators.maxLength(500)]],
  });

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.dialog.close(this.form.getRawValue().reason.trim());
  }
}
