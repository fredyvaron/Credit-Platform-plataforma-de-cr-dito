import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AuthSession } from './auth/auth-session.service';
import { AppConfigService } from './config/app-config.service';
import { DemoStore } from './demo/demo-store.service';
import { demoResponse } from './demo/demo-response';
import { Office, OrganizationProfile, OrganizationProfileRequest } from './models/models';

@Injectable({ providedIn: 'root' })
export class OfficesApi {
  private readonly http = inject(HttpClient);
  private readonly config = inject(AppConfigService);
  private readonly session = inject(AuthSession);
  private readonly demo = inject(DemoStore);

  list(): Observable<Office[]> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.offices());
    }
    return this.http.get<Office[]>(this.config.apiUrl('/offices'));
  }

  profile(): Observable<OrganizationProfile> {
    if (this.session.isDemo()) {
      return demoResponse(() => this.demo.organizationProfile());
    }
    return this.http.get<OrganizationProfile>(this.config.apiUrl('/offices/organization-profile'));
  }

  saveProfile(request: OrganizationProfileRequest): Observable<OrganizationProfile> {
    if (this.session.isDemo()) {
      return demoResponse(() => {
        const session = this.session.session();
        if (!session) {
          throw new Error('La sesión no está disponible.');
        }
        return this.demo.saveProfile(request, session);
      });
    }
    return this.http.put<OrganizationProfile>(
      this.config.apiUrl('/offices/organization-profile'),
      request,
    );
  }
}
