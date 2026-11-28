import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthSession } from './auth-session.service';

describe('AuthSession', () => {
  let testing: HttpTestingController;
  let session: AuthSession;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    testing = TestBed.inject(HttpTestingController);
    session = TestBed.inject(AuthSession);
  });

  afterEach(() => testing.verify());

  it('accepts users without an assigned office', () => {
    session.loginApi('riesgo', 'secreto').subscribe();

    testing.expectOne('/api/auth/login').flush({
      token: 'jwt-de-prueba',
      role: 'GERENTE_RIESGO',
      officeCode: null,
    });

    expect(session.session()).toEqual({
      username: 'riesgo',
      role: 'GERENTE_RIESGO',
      officeCode: null,
      token: 'jwt-de-prueba',
      demo: false,
    });
  });

  it('restores the API session after recreating the app service', () => {
    session.loginApi('riesgo', 'secreto').subscribe();
    testing.expectOne('/api/auth/login').flush({
      token: 'jwt-de-prueba',
      role: 'GERENTE_RIESGO',
      officeCode: null,
    });

    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    testing = TestBed.inject(HttpTestingController);
    session = TestBed.inject(AuthSession);

    expect(session.session()).toEqual({
      username: 'riesgo',
      role: 'GERENTE_RIESGO',
      officeCode: null,
      token: 'jwt-de-prueba',
      demo: false,
    });
  });

  it('clears the persisted session on logout', () => {
    session.loginApi('riesgo', 'secreto').subscribe();
    testing.expectOne('/api/auth/login').flush({
      token: 'jwt-de-prueba',
      role: 'GERENTE_RIESGO',
      officeCode: null,
    });

    session.logout();

    expect(session.session()).toBeNull();
    expect(sessionStorage.getItem('credit-console-session')).toBeNull();
  });

  it('rejects an unknown role', () => {
    let message = '';
    session.loginApi('usuario', 'secreto').subscribe({
      error: (error: unknown) => {
        message = error instanceof Error ? error.message : '';
      },
    });

    testing.expectOne('/api/auth/login').flush({
      token: 'jwt-de-prueba',
      role: 'ROL_INVALIDO',
      officeCode: 'CENTRAL',
    });

    expect(message).toBe('La respuesta de autenticación no tiene el formato esperado.');
    expect(session.isSignedIn()).toBe(false);
  });
});
