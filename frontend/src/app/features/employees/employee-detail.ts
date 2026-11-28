import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { apiErrorMessage } from '../../core/api-error';
import { AuthSession } from '../../core/auth/auth-session.service';
import { can } from '../../core/capabilities';
import { ROLE_LABELS } from '../../core/labels';
import { Employee, Office } from '../../core/models/models';
import { OfficesApi } from '../../core/offices-api.service';
import { EmployeesApi } from './employees-api.service';
import { EmployeeDialog } from './employee-dialog';

@Component({
  selector: 'app-employee-detail',
  imports: [
    RouterLink,
    MatButtonModule,
    MatDialogModule,
    MatProgressSpinnerModule,
    MatSnackBarModule,
  ],
  templateUrl: './employee-detail.html',
  styleUrl: './employee-detail.scss',
})
export class EmployeeDetail implements OnInit {
  private readonly employeesApi = inject(EmployeesApi);
  private readonly officesApi = inject(OfficesApi);
  private readonly route = inject(ActivatedRoute);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);
  readonly auth = inject(AuthSession);

  private readonly id = Number(this.route.snapshot.paramMap.get('id'));
  readonly employee = signal<Employee | null>(null);
  readonly offices = signal<Office[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly roleLabels = ROLE_LABELS;
  readonly canManage = computed(() => can(this.auth.role(), 'employees:manage'));
  readonly office = computed(() => {
    const employee = this.employee();
    return employee
      ? (this.offices().find((office) => office.id === employee.officeId) ?? null)
      : null;
  });

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    forkJoin({
      employee: this.employeesApi.get(this.id),
      offices: this.officesApi.list(),
    }).subscribe({
      next: ({ employee, offices }) => {
        this.employee.set(employee);
        this.offices.set(offices);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error));
        this.loading.set(false);
      },
    });
  }

  edit(employee: Employee): void {
    this.dialog
      .open(EmployeeDialog, {
        data: { offices: this.offices(), employee },
        width: '700px',
        maxWidth: '96vw',
      })
      .afterClosed()
      .subscribe((updated: Employee | undefined) => {
        if (updated) {
          this.employee.set(updated);
          this.snackBar.open('Empleado actualizado.', 'Cerrar', { duration: 3500 });
        }
      });
  }

  deactivate(employee: Employee): void {
    if (!employee.active || !globalThis.confirm(`¿Dar de baja a ${employee.fullName}?`)) {
      return;
    }
    this.employeesApi.deactivate(employee.id).subscribe({
      next: (updated) => {
        this.employee.set(updated);
        this.snackBar.open('Empleado dado de baja. La ficha se conservó.', 'Cerrar', {
          duration: 4000,
        });
      },
      error: (error: unknown) => this.snackBar.open(apiErrorMessage(error), 'Cerrar'),
    });
  }
}
