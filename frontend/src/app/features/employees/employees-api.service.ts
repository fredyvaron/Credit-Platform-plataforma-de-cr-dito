import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { AuthSession } from '../../core/auth/auth-session.service';
import { AppConfigService } from '../../core/config/app-config.service';
import { DemoStore } from '../../core/demo/demo-store.service';
import { demoResponse } from '../../core/demo/demo-response';
import { Employee, EmployeeRequest } from '../../core/models/models';

@Injectable({ providedIn: 'root' })
export class EmployeesApi {
  private readonly http = inject(HttpClient);
  private readonly config = inject(AppConfigService);
  private readonly session = inject(AuthSession);
  private readonly demo = inject(DemoStore);

  list(): Observable<Employee[]> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.employees());
    }
    return this.http.get<Employee[]>(this.config.apiUrl('/employees'));
  }

  get(id: number): Observable<Employee> {
    return this.list().pipe(
      map((employees) => {
        const employee = employees.find((item) => item.id === id);
        if (!employee) {
          throw new Error('El empleado no existe.');
        }
        return employee;
      }),
    );
  }

  create(request: EmployeeRequest): Observable<Employee> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.createEmployee(request, this.session.requireSession()));
    }
    return this.http.post<Employee>(this.config.apiUrl('/employees'), request);
  }

  update(id: number, request: EmployeeRequest): Observable<Employee> {
    if (this.session.isDemo()) {
      return demoResponse(() =>
        this.demo.updateEmployee(id, request, this.session.requireSession()),
      );
    }
    return this.http.put<Employee>(this.config.apiUrl(`/employees/${id}`), request);
  }

  deactivate(id: number): Observable<Employee> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.deactivateEmployee(id, this.session.requireSession()));
    }
    return this.http.post<Employee>(this.config.apiUrl(`/employees/${id}/deactivate`), {});
  }
}
