import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

export interface RejectCreditDialogData {
  creditId: number;
}

@Component({
  selector: 'app-reject-credit-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
  ],
  template: `
    <h2 mat-dialog-title>Rechazar solicitud</h2>
    <mat-dialog-content>
      <p>Indique el motivo por el que se rechaza la solicitud #{{ data.creditId }}.</p>
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <mat-form-field appearance="outline" class="reason-field">
          <mat-label>Motivo del rechazo</mat-label>
          <textarea matInput formControlName="reason" rows="4" maxlength="1000" required></textarea>
          @if (form.controls.reason.touched && form.controls.reason.invalid) {
            <mat-error>Ingrese un motivo de hasta 1000 caracteres.</mat-error>
          }
        </mat-form-field>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" (click)="dialog.close(null)">Cancelar</button>
      <button mat-flat-button color="warn" type="button" (click)="submit()">Rechazar</button>
    </mat-dialog-actions>
  `,
  styles: `
    p {
      color: var(--ink-muted);
      line-height: 1.55;
    }

    .reason-field {
      width: 100%;
      margin-top: 8px;
    }
  `,
})
export class RejectCreditDialog {
  readonly data = inject<RejectCreditDialogData>(MAT_DIALOG_DATA);
  readonly dialog = inject(MatDialogRef<RejectCreditDialog, string | null>);
  private readonly formBuilder = inject(FormBuilder);

  readonly form = this.formBuilder.nonNullable.group({
    reason: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(1000)]],
  });

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.dialog.close(this.form.controls.reason.value.trim());
  }
}
