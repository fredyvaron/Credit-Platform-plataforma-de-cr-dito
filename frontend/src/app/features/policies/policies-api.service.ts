import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AuthSession } from '../../core/auth/auth-session.service';
import { AppConfigService } from '../../core/config/app-config.service';
import { DemoStore } from '../../core/demo/demo-store.service';
import { demoResponse, demoUnavailable } from '../../core/demo/demo-response';
import {
  MinimumWage,
  MinimumWageRequest,
  Policy,
  PolicyAuditEvent,
  PolicyRequest,
  PolicyVariable,
  PolicyVariableRequest,
  ReferenceAuditEvent,
  RiskGroup,
  RiskGroupsUpdateRequest,
} from '../../core/models/models';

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

  variables(): Observable<PolicyVariable[]> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.get<PolicyVariable[]>(this.config.apiUrl('/policies/variables'));
  }

  minimumWages(): Observable<MinimumWage[]> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.get<MinimumWage[]>(this.config.apiUrl('/policies/minimum-wages'));
  }

  createMinimumWage(request: MinimumWageRequest): Observable<MinimumWage> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.post<MinimumWage>(this.config.apiUrl('/policies/minimum-wages'), request);
  }

  updateMinimumWage(request: MinimumWageRequest): Observable<MinimumWage> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.put<MinimumWage>(
      this.config.apiUrl(`/policies/minimum-wages/${request.validYear}`),
      request,
    );
  }

  minimumWageAudit(year: number): Observable<ReferenceAuditEvent[]> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.get<ReferenceAuditEvent[]>(
      this.config.apiUrl(`/policies/minimum-wages/${year}/audit`),
    );
  }

  riskGroups(): Observable<RiskGroup[]> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.get<RiskGroup[]>(this.config.apiUrl('/policies/risk-groups'));
  }

  replaceRiskGroups(request: RiskGroupsUpdateRequest): Observable<RiskGroup[]> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.put<RiskGroup[]>(this.config.apiUrl('/policies/risk-groups'), request);
  }

  riskGroupAudit(): Observable<ReferenceAuditEvent[]> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.get<ReferenceAuditEvent[]>(this.config.apiUrl('/policies/risk-groups/audit'));
  }

  createVariable(request: PolicyVariableRequest): Observable<PolicyVariable> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.post<PolicyVariable>(this.config.apiUrl('/policies/variables'), request);
  }

  updateVariable(request: PolicyVariableRequest): Observable<PolicyVariable> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.put<PolicyVariable>(
      this.config.apiUrl(`/policies/variables/${encodeURIComponent(request.code)}`),
      request,
    );
  }

  /** null si se borró; la variable desactivada si una versión anterior de la política la usó. */
  deleteVariable(code: string, changeReason: string): Observable<PolicyVariable | null> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.delete<PolicyVariable | null>(
      this.config.apiUrl(`/policies/variables/${encodeURIComponent(code)}`),
      { body: { changeReason } },
    );
  }

  variableAudit(code: string): Observable<ReferenceAuditEvent[]> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.get<ReferenceAuditEvent[]>(
      this.config.apiUrl(`/policies/variables/${encodeURIComponent(code)}/audit`),
    );
  }
}
