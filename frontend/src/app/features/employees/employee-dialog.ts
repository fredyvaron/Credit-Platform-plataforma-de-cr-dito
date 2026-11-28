import { Component, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { apiErrorMessage } from '../../core/api-error';
import { ROLE_LABELS } from '../../core/labels';
import { Employee, EmployeeRequest, Office, Role, ROLES } from '../../core/models/models';
import { EmployeesApi } from './employees-api.service';

export interface EmployeeDialogData {
  offices: Office[];
  employee?: Employee;
}

@Component({
  selector: 'app-employee-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './employee-dialog.html',
})
export class EmployeeDialog {
  readonly data = inject<EmployeeDialogData>(MAT_DIALOG_DATA);
  private readonly dialog = inject(MatDialogRef<EmployeeDialog, Employee>);
  private readonly employeesApi = inject(EmployeesApi);
  private readonly formBuilder = inject(FormBuilder);
  readonly saving = signal(false);
  readonly error = signal<string | null>(null);
  readonly roleLabels = ROLE_LABELS;
  readonly editableRoles: Role[] = ROLES.filter(
    (role) => role !== 'GERENTE_RIESGO' && role !== 'ADMINISTRADOR_RRHH',
  );
  readonly roleOptions = computed(() => {
    const currentRole = this.data.employee?.role;
    return currentRole && !this.editableRoles.includes(currentRole)
      ? [...this.editableRoles, currentRole]
      : this.editableRoles;
  });
  readonly form = this.formBuilder.nonNullable.group({
    documentNumber: [
      this.data.employee?.documentNumber ?? '',
      [Validators.required, Validators.maxLength(255)],
    ],
    fullName: [
      this.data.employee?.fullName ?? '',
      [Validators.required, Validators.maxLength(255)],
    ],
    role: [this.data.employee?.role ?? ('ASESOR_COMERCIAL' as Role), Validators.required],
    branchName: [this.data.employee?.branchName ?? '', Validators.maxLength(255)],
    officeId: this.formBuilder.control<number | null>(this.data.employee?.officeId ?? null, [
      Validators.required,
      Validators.min(1),
    ]),
  });

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const values = this.form.getRawValue();
    if (values.officeId === null) {
      return;
    }
    const request: EmployeeRequest = {
      ...values,
      documentNumber: values.documentNumber.trim(),
      fullName: values.fullName.trim(),
      branchName: values.branchName.trim(),
      officeId: values.officeId,
    };
    this.saving.set(true);
    this.error.set(null);
    const operation = this.data.employee
      ? this.employeesApi.update(this.data.employee.id, request)
      : this.employeesApi.create(request);
    operation.subscribe({
      next: (employee) => {
        this.saving.set(false);
        this.dialog.close(employee);
      },
      error: (error: unknown) => {
        this.saving.set(false);
        this.error.set(apiErrorMessage(error));
      },
    });
  }
}
