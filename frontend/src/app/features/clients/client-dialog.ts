import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { apiErrorMessage } from '../../core/api-error';
import { birthDateValidator, todayIso } from '../../core/birth-date';
import { Client, ClientType, Office } from '../../core/models/models';
import { ClientsApi } from './clients-api.service';

export interface ClientDialogData {
  offices: Office[];
}

@Component({
  selector: 'app-client-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './client-dialog.html',
  styleUrl: './client-dialog.scss',
})
export class ClientDialog {
  readonly data = inject<ClientDialogData>(MAT_DIALOG_DATA);
  private readonly dialog = inject(MatDialogRef<ClientDialog, Client>);
  private readonly clientsApi = inject(ClientsApi);
  private readonly formBuilder = inject(FormBuilder);

  readonly saving = signal(false);
  readonly error = signal<string | null>(null);
  readonly form = this.formBuilder.nonNullable.group({
    documentNumber: ['', [Validators.required, Validators.maxLength(255)]],
    fullName: ['', [Validators.required, Validators.maxLength(255)]],
    email: ['', [Validators.email, Validators.maxLength(255)]],
    phone: ['', [Validators.maxLength(30)]],
    officeId: this.formBuilder.control<number | null>(null, [Validators.required]),
    clientType: this.formBuilder.nonNullable.control<ClientType>('PERSONA_NATURAL'),
    birthDate: ['', [Validators.required, birthDateValidator]],
  });

  constructor() {
    // La fecha de nacimiento solo aplica a personas naturales.
    this.form.controls.clientType.valueChanges.subscribe((type) => {
      const birthDate = this.form.controls.birthDate;
      if (type === 'PERSONA_JURIDICA') {
        birthDate.reset('');
        birthDate.disable();
      } else {
        birthDate.enable();
      }
    });
  }
  readonly maxBirthDate = todayIso();

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const values = this.form.getRawValue();
    if (values.officeId === null) {
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    this.clientsApi
      .create({
        documentNumber: values.documentNumber.trim(),
        fullName: values.fullName.trim(),
        email: values.email.trim(),
        phone: values.phone.trim(),
        officeId: values.officeId,
        clientType: values.clientType,
        birthDate: values.clientType === 'PERSONA_JURIDICA' ? null : values.birthDate,
      })
      .subscribe({
        next: (client) => {
          this.saving.set(false);
          this.dialog.close(client);
        },
        error: (error: unknown) => {
          this.saving.set(false);
          this.error.set(apiErrorMessage(error));
        },
      });
  }
}
