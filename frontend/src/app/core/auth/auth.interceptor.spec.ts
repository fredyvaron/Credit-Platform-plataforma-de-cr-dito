import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { AuthSession } from './auth-session.service';

describe('authInterceptor', () => {
  let http: HttpClient;
  let testing: HttpTestingController;
  let session: AuthSession;
  const navigate = vi.fn(() => Promise.resolve(true));

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: Router, useValue: { navigate } },
      ],
    });
    http = TestBed.inject(HttpClient);
    testing = TestBed.inject(HttpTestingController);
    session = TestBed.inject(AuthSession);
  });

  afterEach(() => testing.verify());

  function loginApi(): void {
    session.loginApi('usuario', 'secreto').subscribe();
    testing.expectOne('/api/auth/login').flush({
      token: 'jwt-de-prueba',
      role: 'CAJERO',
      officeCode: 'BOG-01',
    });
  }

  it('adds Bearer only to gateway requests', () => {
    loginApi();

    http.get('/api/clients').subscribe();
    const gateway = testing.expectOne('/api/clients');
    expect(gateway.request.headers.get('Authorization')).toBe('Bearer jwt-de-prueba');
    gateway.flush([]);

    http.get('/assets/other.json').subscribe();
    const external = testing.expectOne('/assets/other.json');
    expect(external.request.headers.has('Authorization')).toBe(false);
    external.flush({});
  });

  it('clears the session after an authenticated 401', () => {
    loginApi();
    expect(session.isSignedIn()).toBe(true);

    http.get('/api/credits').subscribe({ error: () => undefined });
    testing
      .expectOne('/api/credits')
      .flush({ message: 'No autorizado' }, { status: 401, statusText: 'Unauthorized' });

    expect(session.isSignedIn()).toBe(false);
    expect(navigate).toHaveBeenCalledWith(['/login'], {
      queryParams: { expired: '1' },
    });
  });
});
