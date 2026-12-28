import { HttpRequest, HttpResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { firstValueFrom, of, Subject, throwError } from 'rxjs';
import { SessionService } from '../auth/session/session.service';
import { AuthApiService } from '../auth/api/auth-api.service';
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

  it.each([403, 404, 500, 0])('keeps the renewed session when retry fails with %s', async (status) => {
    const auth = TestBed.inject(AuthApiService) as unknown as { refresh: ReturnType<typeof vi.fn> };
    auth.refresh.mockReturnValue(of({ token: 'new', refreshToken: 'rotated', userId: 3, role: 'USER' }));
    const session = TestBed.inject(SessionService);
    session.setSession({ token: 'old', refreshToken: 'once', userId: 3, role: 'USER' });
    let attempt = 0;
    const result = TestBed.runInInjectionContext(() => authInterceptor(new HttpRequest('GET', `${appEnvironment.apiBaseUrl}/users/id/3`), () => throwError(() => ({ status: ++attempt === 1 ? 401 : status }))));
    await expect(firstValueFrom(result)).rejects.toEqual({ status });
    expect(session.token()).toBe('new');
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('shares concurrent refresh and reuses the new access for a late 401', async () => {
    const refresh = new Subject<{ token: string; refreshToken: string; userId: number; role: 'USER' }>();
    const auth = TestBed.inject(AuthApiService) as unknown as { refresh: ReturnType<typeof vi.fn> };
    auth.refresh.mockReturnValue(refresh);
    TestBed.inject(SessionService).setSession({ token: 'old', refreshToken: 'once', userId: 3, role: 'USER' });
    const late = new Subject<HttpResponse<unknown>>();
    const invoke = (delayed = false) => TestBed.runInInjectionContext(() => authInterceptor(new HttpRequest('GET', `${appEnvironment.apiBaseUrl}/users/id/3`), request => request.headers.get('Authorization') === 'Bearer old' ? delayed ? late : throwError(() => ({ status: 401 })) : of(new HttpResponse({ status: 200 }))));
    const third = firstValueFrom(invoke(true));
    const first = firstValueFrom(invoke());
    const second = firstValueFrom(invoke());
    expect(auth.refresh).toHaveBeenCalledTimes(1);
    refresh.next({ token: 'new', refreshToken: 'rotated', userId: 3, role: 'USER' });
    refresh.complete();
    late.error({ status: 401 });
    await Promise.all([first, second, third]);
    expect(auth.refresh).toHaveBeenCalledTimes(1);
  });

  it('does not resurrect or clear a replacement account after late refresh', async () => {
    const refresh = new Subject<unknown>();
    const auth = TestBed.inject(AuthApiService) as unknown as { refresh: ReturnType<typeof vi.fn> };
    auth.refresh.mockReturnValue(refresh);
    const session = TestBed.inject(SessionService);
    session.setSession({ token: 'old', refreshToken: 'once', userId: 3, role: 'USER' });
    const result = firstValueFrom(TestBed.runInInjectionContext(() => authInterceptor(new HttpRequest('GET', `${appEnvironment.apiBaseUrl}/users/id/3`), () => throwError(() => ({ status: 401 })))));
    session.clear();
    session.setSession({ token: 'other', refreshToken: 'other-refresh', userId: 9, role: 'ADMIN' });
    refresh.next({ token: 'new', refreshToken: 'rotated', userId: 3, role: 'USER' });
    refresh.complete();
    await expect(result).rejects.toBeDefined();
    expect(session.token()).toBe('other');
    expect(router.navigate).not.toHaveBeenCalled();
  });
  it('never replays a private location PUT body after401, even with a usable refresh', async () => {
    const session=TestBed.inject(SessionService);
    session.setSession({token:'old',refreshToken:'refresh',userId:3,role:'USER'});
    const auth=TestBed.inject(AuthApiService) as unknown as {refresh:ReturnType<typeof vi.fn>};
    auth.refresh.mockReturnValue(of({token:'new',refreshToken:'new-r',userId:3,role:'USER'}));
    const next=vi.fn(()=>throwError(()=>({status:401})));
    const result=TestBed.runInInjectionContext(()=>authInterceptor(new HttpRequest('PUT',`${appEnvironment.apiBaseUrl}/users/3/location`,{latitude:12.345678,longitude:-76.543219,consent:true}),next));
    await expect(firstValueFrom(result)).rejects.toEqual({status:401});
    expect(next).toHaveBeenCalledTimes(1);expect(auth.refresh).not.toHaveBeenCalled();
    expect(localStorage.getItem('musicmatch.session')).not.toContain('latitude');
  });
});
