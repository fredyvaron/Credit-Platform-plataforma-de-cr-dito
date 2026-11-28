import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, map, tap } from 'rxjs';
import { AppConfigService } from '../config/app-config.service';
import { LoginResponse, ROLES, Role, Session } from '../models/models';

const SESSION_STORAGE_KEY = 'credit-console-session';

function isRole(value: string): value is Role {
  return (ROLES as readonly string[]).includes(value);
}

function isPersistedSession(value: unknown): value is Session {
  if (!value || typeof value !== 'object') {
    return false;
  }
  const candidate = value as Record<string, unknown>;
  return (
    typeof candidate['username'] === 'string' &&
    typeof candidate['role'] === 'string' &&
    isRole(candidate['role']) &&
    (typeof candidate['officeCode'] === 'string' || candidate['officeCode'] === null) &&
    (typeof candidate['token'] === 'string' || candidate['token'] === null) &&
    typeof candidate['demo'] === 'boolean' &&
    (candidate['demo'] ? candidate['token'] === null : typeof candidate['token'] === 'string')
  );
}

@Injectable({ providedIn: 'root' })
export class AuthSession {
  private readonly http = inject(HttpClient);
  private readonly config = inject(AppConfigService);
  private readonly state = signal<Session | null>(this.restoreSession());

  readonly session = this.state.asReadonly();
  readonly isSignedIn = computed(() => this.state() !== null);
  readonly isDemo = computed(() => this.state()?.demo === true);
  readonly role = computed(() => this.state()?.role ?? null);

  loginApi(username: string, password: string): Observable<void> {
    return this.http
      .post<LoginResponse>(this.config.apiUrl('/auth/login'), { username, password })
      .pipe(
        map((response) => {
          const role = response.role;
          if (!response.token || !isRole(role)) {
            throw new Error('La respuesta de autenticación no tiene el formato esperado.');
          }
          return {
            token: response.token,
            role,
            officeCode: response.officeCode ?? null,
          };
        }),
        tap((response) => {
          const session: Session = {
            username,
            role: response.role,
            officeCode: response.officeCode,
            token: response.token,
            demo: false,
          };
          this.persistSession(session);
          this.state.set(session);
        }),
        map(() => undefined),
      );
  }

  loginDemo(role: Role): void {
    const session: Session = {
      username: `demo.${role.toLowerCase()}`,
      role,
      officeCode: 'BOG-01',
      token: null,
      demo: true,
    };
    this.persistSession(session);
    this.state.set(session);
  }

  logout(): void {
    this.state.set(null);
    sessionStorage.removeItem(SESSION_STORAGE_KEY);
  }

  requireSession(): Session {
    const session = this.state();
    if (!session) {
      throw new Error('No hay una sesión activa');
    }
    return session;
  }

  private restoreSession(): Session | null {
    const serialized = sessionStorage.getItem(SESSION_STORAGE_KEY);
    if (serialized === null) {
      return null;
    }

    let parsed: unknown;
    try {
      parsed = JSON.parse(serialized);
    } catch (error) {
      if (!(error instanceof SyntaxError)) {
        throw error;
      }
      sessionStorage.removeItem(SESSION_STORAGE_KEY);
      return null;
    }

    if (!isPersistedSession(parsed)) {
      sessionStorage.removeItem(SESSION_STORAGE_KEY);
      return null;
    }
    return parsed;
  }

  private persistSession(session: Session): void {
    sessionStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
  }
}
