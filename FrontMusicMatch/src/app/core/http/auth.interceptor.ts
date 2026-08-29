import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { AuthApiService } from '../auth/auth-api.service';
import { SessionService } from '../auth/session.service';
import { appEnvironment } from '../config/app-environment';

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const session = inject(SessionService);
  const authApi = inject(AuthApiService);
  const router = inject(Router);
  if (!request.url.startsWith(`${appEnvironment.apiBaseUrl}/`)) return next(request);

  const publicAuthPath = ['/users/login', '/users/register', '/users/refresh', '/users/logout']
    .some((path) => request.url.endsWith(path));
  if (publicAuthPath) return next(request);

  const token = session.token();
  const authenticatedRequest = token
    ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : request;

  return next(authenticatedRequest).pipe(
    catchError((error: unknown) => {
      if (!(typeof error === 'object' && error !== null && 'status' in error && error.status === 401)) {
        return throwError(() => error);
      }

      const refreshToken = session.refreshToken();
      if (!refreshToken) {
        const hadSession = session.isAuthenticated();
        session.clear();
        if (hadSession) void router.navigate(['/auth/login']);
        return throwError(() => error);
      }

      return authApi.refresh(refreshToken).pipe(
        switchMap((refreshed) => {
          session.setSession(refreshed);
          return next(request.clone({ setHeaders: { Authorization: `Bearer ${refreshed.token}` } }));
        }),
        catchError((refreshError: unknown) => {
          session.clear();
          void router.navigate(['/auth/login']);
          return throwError(() => refreshError);
        }),
      );
    }),
  );
};
