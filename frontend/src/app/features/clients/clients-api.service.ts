import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AuthSession } from '../../core/auth/auth-session.service';
import { AppConfigService } from '../../core/config/app-config.service';
import { DemoStore } from '../../core/demo/demo-store.service';
import { demoResponse } from '../../core/demo/demo-response';
import {
  Client,
  ClientContactRequest,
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
}
