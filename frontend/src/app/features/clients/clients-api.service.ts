import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AuthSession } from '../../core/auth/auth-session.service';
import { AppConfigService } from '../../core/config/app-config.service';
import { DemoStore } from '../../core/demo/demo-store.service';
import { demoResponse, demoUnavailable } from '../../core/demo/demo-response';
import {
  Client,
  ClientContactRequest,
  ClientIdentityAudit,
  ClientIdentityRequest,
  ClientOfficeAudit,
  ClientRequest,
  ClientSegmentAuditEvent,
  ClientSegmentRequest,
} from '../../core/models/models';

@Injectable({ providedIn: 'root' })
export class ClientsApi {
  private readonly http = inject(HttpClient);
  private readonly config = inject(AppConfigService);
  private readonly session = inject(AuthSession);
  private readonly demo = inject(DemoStore);

  list(): Observable<Client[]> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.clients());
    }
    return this.http.get<Client[]>(this.config.apiUrl('/clients'));
  }

  get(id: number): Observable<Client> {
    if (this.session.isDemo()) {
      return demoResponse(() => {
        const client = this.demo.clients().find((item) => item.id === id);
        if (!client) {
          throw new Error('El cliente no existe.');
        }
        return client;
      });
    }
    return this.http.get<Client>(this.config.apiUrl(`/clients/${id}`));
  }

  create(request: ClientRequest): Observable<Client> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.createClient(request, this.session.requireSession()));
    }
    return this.http.post<Client>(this.config.apiUrl('/clients'), request);
  }

  updateContact(id: number, request: ClientContactRequest): Observable<Client> {
    if (this.session.isDemo()) {
      return demoResponse(() =>
        this.demo.updateClientContact(id, request, this.session.requireSession()),
      );
    }
    return this.http.put<Client>(this.config.apiUrl(`/clients/${id}/contact`), request);
  }

  registerBirthDate(id: number, birthDate: string): Observable<Client> {
    if (this.session.isDemo()) {
      return demoResponse(() =>
        this.demo.registerClientBirthDate(id, birthDate, this.session.requireSession()),
      );
    }
    return this.http.put<Client>(this.config.apiUrl(`/clients/${id}/birth-date`), { birthDate });
  }

  updateSegment(id: number, request: ClientSegmentRequest): Observable<Client> {
    if (this.session.isDemo()) {
      return demoResponse(() =>
        this.demo.updateClientSegment(id, request, this.session.requireSession()),
      );
    }
    return this.http.patch<Client>(this.config.apiUrl(`/clients/${id}/segment`), request);
  }

  segmentHistory(id: number): Observable<ClientSegmentAuditEvent[]> {
    if (this.session.isDemo()) {
      return demoResponse(() =>
        this.demo.clientSegmentAuditsFor(id, this.session.requireSession()),
      );
    }
    return this.http.get<ClientSegmentAuditEvent[]>(
      this.config.apiUrl(`/clients/${id}/segment/audit`),
    );
  }

  correctIdentity(id: number, request: ClientIdentityRequest): Observable<Client> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.patch<Client>(this.config.apiUrl(`/clients/${id}/identity`), request);
  }

  identityHistory(id: number): Observable<ClientIdentityAudit[]> {
    if (this.session.isDemo()) {
      return demoResponse(() => []);
    }
    return this.http.get<ClientIdentityAudit[]>(this.config.apiUrl(`/clients/${id}/identity/audit`));
  }

  identityReviewCandidates(): Observable<Client[]> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.get<Client[]>(this.config.apiUrl('/clients/identity/review-candidates'));
  }

  changeOffice(id: number, officeId: number, reason: string): Observable<Client> {
    if (this.session.isDemo()) {
      return demoUnavailable();
    }
    return this.http.patch<Client>(this.config.apiUrl(`/clients/${id}/office`), { officeId, reason });
  }

  officeHistory(id: number): Observable<ClientOfficeAudit[]> {
    if (this.session.isDemo()) {
      return demoResponse(() => []);
    }
    return this.http.get<ClientOfficeAudit[]>(this.config.apiUrl(`/clients/${id}/office/audit`));
  }
}
