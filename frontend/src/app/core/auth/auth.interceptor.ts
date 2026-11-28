import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AppConfigService } from '../config/app-config.service';
import { AuthSession } from './auth-session.service';

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const config = inject(AppConfigService);
  const session = inject(AuthSession);
  const router = inject(Router);
  const current = session.session();
  const gatewayRequest = config.isGatewayRequest(request.url);

  const outgoing =
    current?.token && gatewayRequest
      ? request.clone({ setHeaders: { Authorization: `Bearer ${current.token}` } })
      : request;

  return next(outgoing).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401 && current?.token) {
        session.logout();
        void router.navigate(['/login'], { queryParams: { expired: '1' } });
      }
      return throwError(() => error);
    }),
  );
};
