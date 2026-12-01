import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, switchMap, throwError } from 'rxjs';
import { SessionLifecycleService } from '../auth/session/session-lifecycle.service';
import { SessionService } from '../auth/session/session.service';
import { appEnvironment } from '../config/app-environment';

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const session = inject(SessionService);
  const lifecycle = inject(SessionLifecycleService);
  if (!request.url.startsWith(`${appEnvironment.apiBaseUrl}/`)) return next(request);

  const publicAuthPath = ['/users/login', '/users/register', '/users/refresh', '/users/logout', '/users/password/forgot', '/users/password/reset', '/admin/invitations/accept']
    .some((path) => request.url.endsWith(path));
  if (publicAuthPath) return next(request);

  const token = session.token();
  const generation = session.generation();
  const authenticatedRequest = token
    ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : request;

  return next(authenticatedRequest).pipe(
    catchError((error: unknown) => {
      if (!(typeof error === 'object' && error !== null && 'status' in error && error.status === 401)) {
        return throwError(() => error);
      }

      if (!token) return throwError(() => error);
      // El cuerpo de una captura nunca se reproduce automáticamente, ni tras refresh401.
      if (request.method === 'PUT' && /\/users\/\d+\/location$/.test(request.url)) return throwError(() => error);
      return lifecycle.recover(generation, token).pipe(
        switchMap((access) => generation !== session.generation()
          ? throwError(() => new Error('Sesión abandonada.'))
          : next(request.clone({ setHeaders: { Authorization: `Bearer ${access}` } }))),
      );
    }),
  );
};
