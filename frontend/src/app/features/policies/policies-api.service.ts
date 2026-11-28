import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AuthSession } from '../../core/auth/auth-session.service';
import { AppConfigService } from '../../core/config/app-config.service';
import { DemoStore } from '../../core/demo/demo-store.service';
import { demoResponse } from '../../core/demo/demo-response';
import { Policy, PolicyAuditEvent, PolicyRequest } from '../../core/models/models';

@Injectable({ providedIn: 'root' })
export class PoliciesApi {
  private readonly http = inject(HttpClient);
  private readonly config = inject(AppConfigService);
  private readonly session = inject(AuthSession);
  private readonly demo = inject(DemoStore);

  current(): Observable<Policy> {
    if (this.session.isDemo()) {
      return demoResponse(() => {
        const policy = this.demo.currentPolicy();
        if (!policy) {
          throw new Error('No hay una política vigente.');
        }
        return policy;
      });
    }
    return this.http.get<Policy>(this.config.apiUrl('/policies/current'));
  }

  saveCurrent(request: PolicyRequest): Observable<Policy> {
    if (this.session.isDemo()) {
      return demoResponse(() => {
        const session = this.session.session();
        if (!session) {
          throw new Error('La sesión no está disponible.');
        }
        return this.demo.saveCurrentPolicy(request, session);
      });
    }
    return this.http.put<Policy>(this.config.apiUrl('/policies/current'), request);
  }

  auditCurrent(): Observable<PolicyAuditEvent[]> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.policyAudit());
    }
    return this.http.get<PolicyAuditEvent[]>(this.config.apiUrl('/policies/current/audit'));
  }
}
