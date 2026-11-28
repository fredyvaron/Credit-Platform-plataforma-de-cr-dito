import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatRadioModule } from '@angular/material/radio';
import { ComplianceReviewRequest } from '../models/models';

export interface ComplianceReviewDialogData {
  creditId: number;
  applicantName?: string;
  hasCoDebtor: boolean;
}

@Component({
  selector: 'app-compliance-review-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatRadioModule,
  ],
  template: `
    <h2 mat-dialog-title>Dictamen de cumplimiento</h2>
    <mat-dialog-content>
      <p>
        La solicitud #{{ data.creditId }} quedó pendiente de revisión por presentar una condición de
        cumplimiento (PEP o residencia fiscal). El dictamen habilita o rechaza la solicitud; no
        recalcula el riesgo ni los ratios financieros.
      </p>
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <mat-radio-group formControlName="decision" class="decision-group" aria-label="Decisión">
          <mat-radio-button value="APPROVED">Aprobar cumplimiento</mat-radio-button>
          <mat-radio-button value="REJECTED">Rechazar cumplimiento</mat-radio-button>
        </mat-radio-group>

        <mat-form-field appearance="outline" class="full-width">
          <mat-label>Observaciones del dictamen</mat-label>
          <textarea
            matInput
            formControlName="notes"
            rows="4"
            maxlength="1000"
            placeholder="Detalle la revisión realizada"
          ></textarea>
          <mat-hint align="end">{{ form.controls.notes.value?.length ?? 0 }}/1000</mat-hint>
          @if (form.controls.notes.touched && form.controls.notes.invalid) {
            <mat-error>El rechazo requiere un motivo de hasta 1000 caracteres.</mat-error>
          }
        </mat-form-field>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" (click)="dialog.close()">Cancelar</button>
      <button mat-flat-button color="primary" type="button" (click)="submit()">
        Registrar dictamen
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    p {
      color: var(--ink-muted);
      line-height: 1.55;
    }

    .decision-group {
      display: flex;
      flex-direction: column;
      gap: 4px;
      margin: 12px 0 18px;
    }

    .full-width {
      width: 100%;
    }
  `,
})
export class ComplianceReviewDialog {
  readonly data = inject<ComplianceReviewDialogData>(MAT_DIALOG_DATA);
  readonly dialog = inject(MatDialogRef<ComplianceReviewDialog, ComplianceReviewRequest>);
  private readonly formBuilder = inject(FormBuilder);

  readonly form = this.formBuilder.group({
    decision: this.formBuilder.control<'APPROVED' | 'REJECTED' | null>(null, [Validators.required]),
    notes: this.formBuilder.control<string | null>('', [Validators.maxLength(1000)]),
  });

  submit(): void {
    const decision = this.form.controls.decision.value;
    const notes = (this.form.controls.notes.value ?? '').trim();
    if (decision === 'REJECTED' && !notes) {
      this.form.controls.notes.setErrors({ required: true });
      this.form.controls.notes.markAsTouched();
      return;
    }
    if (this.form.invalid || decision === null) {
      this.form.markAllAsTouched();
      return;
    }
    this.dialog.close({ decision, notes: notes || null });
  }
}
