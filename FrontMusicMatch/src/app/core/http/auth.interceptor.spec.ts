import { HttpRequest, HttpResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { firstValueFrom, of, throwError } from 'rxjs';
import { SessionService } from '../auth/session.service';
import { appEnvironment } from '../config/app-environment';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  const router = { navigate: vi.fn(() => Promise.resolve(true)) };

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [{ provide: Router, useValue: router }, SessionService] });
    router.navigate.mockClear();
  });

  it('adds the MusicMatch bearer token', async () => {
    TestBed.inject(SessionService).setSession({ token: 'jwt', userId: 3 });
    let authorization = '';
    const request = new HttpRequest('GET', `${appEnvironment.apiBaseUrl}/users/id/3`);
    await firstValueFrom(TestBed.runInInjectionContext(() => authInterceptor(request, (next) => { authorization = next.headers.get('Authorization') ?? ''; return of(new HttpResponse({ status: 200 })); })));
    expect(authorization).toBe('Bearer jwt');
  });

  it('clears the session and redirects after a 401', async () => {
    TestBed.inject(SessionService).setSession({ token: 'jwt', userId: 3 });
    await expect(firstValueFrom(TestBed.runInInjectionContext(() => authInterceptor(new HttpRequest('GET', `${appEnvironment.apiBaseUrl}/users`), () => throwError(() => ({ status: 401 })))))).rejects.toEqual({ status: 401 });
    expect(TestBed.inject(SessionService).isAuthenticated()).toBe(false);
    expect(router.navigate).toHaveBeenCalledWith(['/auth/login']);
  });
});
