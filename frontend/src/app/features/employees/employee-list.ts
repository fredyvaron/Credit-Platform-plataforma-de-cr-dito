import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { apiErrorMessage } from '../../core/api-error';
import { AuthSession } from '../../core/auth/auth-session.service';
import { can } from '../../core/capabilities';
import { pageSlice } from '../../core/format';
import { ROLE_LABELS } from '../../core/labels';
import { Employee, Office, ROLES, Role } from '../../core/models/models';
import { OfficesApi } from '../../core/offices-api.service';
import { EmployeesApi } from './employees-api.service';
import { EmployeeDialog } from './employee-dialog';

@Component({
  selector: 'app-employee-list',
  imports: [
    RouterLink,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatPaginatorModule,
    MatProgressSpinnerModule,
    MatSnackBarModule,
  ],
  templateUrl: './employee-list.html',
  styleUrl: './employee-list.scss',
})
export class EmployeeList implements OnInit {
  private readonly employeesApi = inject(EmployeesApi);
  private readonly officesApi = inject(OfficesApi);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);
  readonly auth = inject(AuthSession);

  readonly employees = signal<Employee[]>([]);
  readonly offices = signal<Office[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly search = signal('');
  readonly roleFilter = signal<Role | 'ALL'>('ALL');
  readonly pageIndex = signal(0);
  readonly pageSize = signal(10);
  readonly roles = ROLES;
  readonly roleLabels = ROLE_LABELS;
  readonly canManage = computed(() => can(this.auth.role(), 'employees:manage'));

  readonly filtered = computed(() => {
    const term = this.search().trim().toLowerCase();
    const role = this.roleFilter();
    return [...this.employees()]
      .filter((employee) => {
        if (role !== 'ALL' && employee.role !== role) {
          return false;
        }
        if (!term) {
          return true;
        }
        return [employee.fullName, employee.documentNumber, employee.branchName]
          .join(' ')
          .toLowerCase()
          .includes(term);
      })
      .sort((left, right) => left.fullName.localeCompare(right.fullName));
  });
  readonly paged = computed(() => pageSlice(this.filtered(), this.pageIndex(), this.pageSize()));

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    forkJoin({
      employees: this.employeesApi.list(),
      offices: this.officesApi.list(),
    }).subscribe({
      next: ({ employees, offices }) => {
        this.employees.set(employees);
        this.offices.set(offices);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error));
        this.loading.set(false);
      },
    });
  }

  onSearch(event: Event): void {
    this.search.set((event.target as HTMLInputElement).value);
    this.pageIndex.set(0);
  }

  onRoleChange(role: Role | 'ALL'): void {
    this.roleFilter.set(role);
    this.pageIndex.set(0);
  }

  onPage(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
  }

  officeName(id: number): string {
    return this.offices().find((office) => office.id === id)?.name ?? `Oficina ${id}`;
  }

  openCreate(): void {
    this.openEmployeeDialog();
  }

  edit(employee: Employee): void {
    this.openEmployeeDialog(employee);
  }

  deactivate(employee: Employee): void {
    if (!employee.active || !globalThis.confirm(`¿Dar de baja a ${employee.fullName}?`)) {
      return;
    }
    this.employeesApi.deactivate(employee.id).subscribe({
      next: (updated) => {
        this.replaceEmployee(updated);
        this.snackBar.open('Empleado dado de baja. La ficha se conservó.', 'Cerrar', {
          duration: 4000,
        });
      },
      error: (error: unknown) => this.snackBar.open(apiErrorMessage(error), 'Cerrar'),
    });
  }

  private openEmployeeDialog(employee?: Employee): void {
    this.dialog
      .open(EmployeeDialog, {
        data: { offices: this.offices(), employee },
        width: '700px',
        maxWidth: '96vw',
      })
      .afterClosed()
      .subscribe((saved: Employee | undefined) => {
        if (saved) {
          this.replaceEmployee(saved);
          if (!employee) {
            this.pageIndex.set(0);
          }
          this.snackBar.open(employee ? 'Empleado actualizado.' : 'Empleado creado.', 'Cerrar', {
            duration: 3500,
          });
        }
      });
  }

  private replaceEmployee(saved: Employee): void {
    this.employees.update((items) => {
      const exists = items.some((item) => item.id === saved.id);
      return exists
        ? items.map((item) => (item.id === saved.id ? saved : item))
        : [saved, ...items];
    });
  }
}
