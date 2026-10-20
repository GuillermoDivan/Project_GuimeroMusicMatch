import { HttpRequest, HttpResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { firstValueFrom, of, throwError } from 'rxjs';
import { SessionService } from '../auth/session.service';
import { AuthApiService } from '../auth/auth-api.service';
import { appEnvironment } from '../config/app-environment';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  const router = { navigate: vi.fn(() => Promise.resolve(true)) };

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [{ provide: Router, useValue: router }, SessionService, { provide: AuthApiService, useValue: { refresh: vi.fn(() => throwError(() => ({ status: 401 }))) } }] });
    router.navigate.mockClear();
  });

  it('adds the MusicMatch bearer token', async () => {
    TestBed.inject(SessionService).setSession({ token: 'jwt', refreshToken: 'refresh', userId: 3, role: 'USER' });
    let authorization = '';
    const request = new HttpRequest('GET', `${appEnvironment.apiBaseUrl}/users/id/3`);
    await firstValueFrom(TestBed.runInInjectionContext(() => authInterceptor(request, (next) => { authorization = next.headers.get('Authorization') ?? ''; return of(new HttpResponse({ status: 200 })); })));
    expect(authorization).toBe('Bearer jwt');
  });

  it('leaves non-API and public authentication requests untouched', async () => {
    const requests: HttpRequest<unknown>[] = [];
    const next = (request: HttpRequest<unknown>) => {
      requests.push(request);
      return of(new HttpResponse({ status: 200 }));
    };
    await firstValueFrom(TestBed.runInInjectionContext(() => authInterceptor(new HttpRequest('POST', `${appEnvironment.apiBaseUrl}/users/login`, null), next)));
    await firstValueFrom(TestBed.runInInjectionContext(() => authInterceptor(new HttpRequest('GET', 'https://example.com/resource'), next)));
    expect(requests[0].headers.has('Authorization')).toBe(false);
    expect(requests[1].headers.has('Authorization')).toBe(false);
  });

  it('clears the session and redirects after a 401', async () => {
    TestBed.inject(SessionService).setSession({ token: 'jwt', refreshToken: 'refresh', userId: 3, role: 'USER' });
    await expect(firstValueFrom(TestBed.runInInjectionContext(() => authInterceptor(new HttpRequest('GET', `${appEnvironment.apiBaseUrl}/users`), () => throwError(() => ({ status: 401 })))))).rejects.toEqual({ status: 401 });
    expect(TestBed.inject(SessionService).isAuthenticated()).toBe(false);
    expect(router.navigate).toHaveBeenCalledWith(['/auth/login']);
  });

  it('refreshes the session and retries the original request after a 401', async () => {
    const refreshed = { token: 'new-jwt', refreshToken: 'new-refresh', userId: 3, role: 'USER' as const };
    const authApi = TestBed.inject(AuthApiService) as unknown as { refresh: ReturnType<typeof vi.fn> };
    authApi.refresh.mockReturnValue(of(refreshed));
    TestBed.inject(SessionService).setSession({ token: 'jwt', refreshToken: 'refresh', userId: 3, role: 'USER' });
    let attempts = 0;
    let retriedAuthorization = '';
    const next = (request: HttpRequest<unknown>) => {
      attempts += 1;
      retriedAuthorization = request.headers.get('Authorization') ?? '';
      return attempts === 1 ? throwError(() => ({ status: 401 })) : of(new HttpResponse({ status: 200 }));
    };

    await firstValueFrom(TestBed.runInInjectionContext(() => authInterceptor(new HttpRequest('GET', `${appEnvironment.apiBaseUrl}/users`), next)));
    expect(authApi.refresh).toHaveBeenCalledWith('refresh');
    expect(retriedAuthorization).toBe('Bearer new-jwt');
    expect(TestBed.inject(SessionService).token()).toBe('new-jwt');
  });

  it('does not redirect an unauthenticated request without a refresh token', async () => {
    await expect(firstValueFrom(TestBed.runInInjectionContext(() => authInterceptor(new HttpRequest('GET', `${appEnvironment.apiBaseUrl}/users`), () => throwError(() => ({ status: 401 })))))).rejects.toEqual({ status: 401 });
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('preserves ADMIN without USER privileges when refreshing administration', async () => {
    const refreshed = { token: 'admin-new', refreshToken: 'admin-refresh-new', userId: 9, role: 'ADMIN' as const };
    const authApi = TestBed.inject(AuthApiService) as unknown as { refresh: ReturnType<typeof vi.fn> };
    authApi.refresh.mockReturnValue(of(refreshed));
    TestBed.inject(SessionService).setSession({ token: 'admin-old', refreshToken: 'admin-refresh', userId: 9, role: 'ADMIN' });
    const authorizations: (string | null)[] = [];
    await firstValueFrom(TestBed.runInInjectionContext(() => authInterceptor(
      new HttpRequest('GET', `${appEnvironment.apiBaseUrl}/admin/reports`),
      (request) => {
        authorizations.push(request.headers.get('Authorization'));
        return authorizations.length === 1 ? throwError(() => ({ status: 401 })) : of(new HttpResponse({ status: 200 }));
      },
    )));
    expect(authorizations).toEqual(['Bearer admin-old', 'Bearer admin-new']);
    expect(authApi.refresh).toHaveBeenCalledWith('admin-refresh');
    expect(TestBed.inject(SessionService).session()).toEqual(refreshed);
    expect(router.navigate).not.toHaveBeenCalled();
  });
});
