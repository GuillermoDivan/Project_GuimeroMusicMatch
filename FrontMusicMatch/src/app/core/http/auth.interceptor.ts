import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { SessionService } from '../auth/session.service';
import { appEnvironment } from '../config/app-environment';

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const session = inject(SessionService);
  const router = inject(Router);
  if (!request.url.startsWith(`${appEnvironment.apiBaseUrl}/`)) return next(request);

  const token = session.token();
  const authenticatedRequest = token
    ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : request;

  return next(authenticatedRequest).pipe(
    catchError((error: unknown) => {
      if (typeof error === 'object' && error !== null && 'status' in error && error.status === 401) {
        const hadSession = session.isAuthenticated();
        session.clear();
        if (hadSession) void router.navigate(['/auth/login']);
      }
      return throwError(() => error);
    }),
  );
};
