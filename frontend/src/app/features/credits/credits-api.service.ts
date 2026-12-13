import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, from } from 'rxjs';
import { AuthSession } from '../../core/auth/auth-session.service';
import { AppConfigService } from '../../core/config/app-config.service';
import { DemoStore } from '../../core/demo/demo-store.service';
import { demoResponse, demoUnavailable } from '../../core/demo/demo-response';
import {
  CoDebtorRequest,
  ComplianceReviewRequest,
  CorrectCreditRequest,
  CreateCreditRequest,
  Credit,
  CreditDocument,
  CreditDocumentType,
  DisbursementRequest,
  RiskEvaluationDetail,
  StageEvaluation,
} from '../../core/models/models';

@Injectable({ providedIn: 'root' })
export class CreditsApi {
  private readonly http = inject(HttpClient);
  private readonly config = inject(AppConfigService);
  private readonly session = inject(AuthSession);
  private readonly demo = inject(DemoStore);

  list(): Observable<Credit[]> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.credits());
    }
    return this.http.get<Credit[]>(this.config.apiUrl('/credits'));
  }

  get(id: number): Observable<Credit> {
    if (this.session.isDemo()) {
      return demoResponse(() => {
        const credit = this.demo.credits().find((item) => item.id === id);
        if (!credit) {
          throw new Error('La solicitud no existe.');
        }
        return credit;
      });
    }
    return this.http.get<Credit>(this.config.apiUrl(`/credits/${id}`));
  }

  create(request: CreateCreditRequest): Observable<Credit> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.createCredit(request, this.session.requireSession()));
    }
    return this.http.post<Credit>(this.config.apiUrl('/credits'), request);
  }

  retryRisk(id: number): Observable<Credit> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.retryRisk(id, this.session.requireSession()));
    }
    return this.http.post<Credit>(this.config.apiUrl(`/credits/${id}/retry-risk`), {});
  }

  addCoDebtor(id: number, request: CoDebtorRequest): Observable<Credit> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.addCoDebtor(id, request, this.session.requireSession()));
    }
    return this.http.post<Credit>(this.config.apiUrl(`/credits/${id}/co-debtor`), request);
  }

  reviewCompliance(id: number, request: ComplianceReviewRequest): Observable<Credit> {
    if (this.session.isDemo()) {
      return demoResponse(() =>
        this.demo.reviewCompliance(id, request, this.session.requireSession()),
      );
    }
    return this.http.post<Credit>(this.config.apiUrl(`/credits/${id}/compliance-review`), request);
  }

  approve(id: number, reason: string | null): Observable<Credit> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.approve(id, this.session.requireSession(), reason));
    }
    return this.http.post<Credit>(this.config.apiUrl(`/credits/${id}/approve`), {
      reason,
    });
  }

  reject(id: number, reason: string): Observable<Credit> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.reject(id, this.session.requireSession(), reason));
    }
    return this.http.post<Credit>(this.config.apiUrl(`/credits/${id}/reject`), { reason });
  }

  disburse(id: number, request: DisbursementRequest): Observable<Credit> {
    if (this.session.isDemo()) {
      const session = this.session.requireSession();
      return demoResponse(() => this.demo.disburse(id, request, session.username));
    }
    return this.http.post<Credit>(this.config.apiUrl(`/credits/${id}/disburse`), request);
  }

  listDocuments(id: number): Observable<CreditDocument[]> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.documentsForCredit(id));
    }
    return this.http.get<CreditDocument[]>(this.config.apiUrl(`/credits/${id}/documents`));
  }

  uploadDocument(id: number, file: File, type: CreditDocumentType): Observable<CreditDocument> {
    if (this.session.isDemo()) {
      const session = this.session.requireSession();
      return from(this.demo.uploadDocument(id, type, file, session.username));
    }
    const data = new FormData();
    data.append('file', file, file.name);
    return this.http.post<CreditDocument>(
      this.config.apiUrl(`/credits/${id}/documents?type=${type}`),
      data,
    );
  }

  downloadDocument(id: number, documentId: string): Observable<Blob> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.documentContent(id, documentId));
    }
    return this.http.get(this.config.apiUrl(`/credits/${id}/documents/${documentId}`), {
      responseType: 'blob',
    });
  }

  riskEvaluation(id: number): Observable<RiskEvaluationDetail> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.get<RiskEvaluationDetail>(this.config.apiUrl(`/credits/${id}/risk-evaluation`));
  }

  resubmitRisk(id: number, request: CorrectCreditRequest): Observable<Credit> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.post<Credit>(this.config.apiUrl(`/credits/${id}/resubmit-risk`), request);
  }

  stageEvaluations(id: number): Observable<StageEvaluation[]> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.get<StageEvaluation[]>(this.config.apiUrl(`/credits/${id}/stage-evaluations`));
  }
}
