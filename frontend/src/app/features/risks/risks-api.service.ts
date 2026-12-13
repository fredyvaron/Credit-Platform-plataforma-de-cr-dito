import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AuthSession } from '../../core/auth/auth-session.service';
import { AppConfigService } from '../../core/config/app-config.service';
import { DemoStore } from '../../core/demo/demo-store.service';
import { demoResponse, demoUnavailable } from '../../core/demo/demo-response';
import {
  ManualRiskRequest,
  RiskEvaluation,
  RuleTestRequest,
  RuleTestResponse,
} from '../../core/models/models';

@Injectable({ providedIn: 'root' })
export class RisksApi {
  private readonly http = inject(HttpClient);
  private readonly config = inject(AppConfigService);
  private readonly session = inject(AuthSession);
  private readonly demo = inject(DemoStore);

  list(): Observable<RiskEvaluation[]> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.riskEvaluations());
    }
    return this.http.get<RiskEvaluation[]>(this.config.apiUrl('/risks'));
  }

  createManual(request: ManualRiskRequest): Observable<RiskEvaluation> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.addManualRisk(request));
    }
    return this.http.post<RiskEvaluation>(this.config.apiUrl('/risks'), request);
  }

  /** Prueba una regla con datos de ejemplo; no consulta el buró ni guarda nada. */
  testRule(request: RuleTestRequest): Observable<RuleTestResponse> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.post<RuleTestResponse>(this.config.apiUrl('/risks/rules/test'), request);
  }
}
