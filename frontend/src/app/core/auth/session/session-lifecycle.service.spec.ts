import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { Subject, firstValueFrom, of, throwError } from 'rxjs';
import { AuthApiService } from '../api/auth-api.service';
import { SessionService } from './session.service';
import { SessionLifecycleService } from './session-lifecycle.service';

describe('SessionLifecycleService', () => {
  const auth = { refresh: vi.fn(), logout: vi.fn() };
  const router = { navigate: vi.fn() };
  beforeEach(() => {
    localStorage.clear();
    vi.clearAllMocks();
    TestBed.configureTestingModule({ providers: [{ provide: AuthApiService, useValue: auth }, { provide: Router, useValue: router }] });
  });
  it.each(['USER', 'ADMIN'] as const)('invalidates %s immediately, revokes captured refresh despite network failure', role => {
    const session = TestBed.inject(SessionService);
    session.setSession({ token: 'old', refreshToken: 'once', userId: 3, role });
    const invalidated = vi.fn();
    session.invalidated.subscribe(invalidated);
    auth.logout.mockReturnValue(throwError(() => ({ status: 0 })));
    TestBed.inject(SessionLifecycleService).logout();
    expect(session.session()).toBeNull();
    expect(invalidated).toHaveBeenCalledTimes(1);
    expect(auth.logout).toHaveBeenCalledWith('once');
    expect(router.navigate).toHaveBeenCalledWith(['/auth/login']);
  });
  it('does not restore session when refresh resolves after logout', async () => {
    const session = TestBed.inject(SessionService);
    session.setSession({ token: 'old', refreshToken: 'once', userId: 3, role: 'USER' });
    const refresh = new Subject<unknown>();
    auth.refresh.mockReturnValue(refresh);
    auth.logout.mockReturnValue(of(undefined));
    const lifecycle = TestBed.inject(SessionLifecycleService);
    const result = firstValueFrom(lifecycle.recover(session.generation(), 'old'));
    lifecycle.logout();
    refresh.next({ token: 'new', refreshToken: 'rotated', userId: 3, role: 'USER' });
    refresh.complete();
    await expect(result).rejects.toThrow('Sesión abandonada');
    expect(session.session()).toBeNull();
    expect(router.navigate).toHaveBeenCalledTimes(1);
  });
  it('renews an expiring JWT through the shared refresh', async () => {
    const token = `header.${btoa(JSON.stringify({ exp: 1 }))}.signature`;
    const session = TestBed.inject(SessionService);
    session.setSession({ token, refreshToken: 'once', userId: 3, role: 'USER' });
    auth.refresh.mockReturnValue(of({ token: 'current', refreshToken: 'rotated', userId: 3, role: 'USER' }));
    const lifecycle = TestBed.inject(SessionLifecycleService);
    await expect(firstValueFrom(lifecycle.credential(session.generation()))).resolves.toBe('current');
    await expect(firstValueFrom(lifecycle.credential(session.generation() - 1))).rejects.toThrow();
  });
  it('logs out without a session without a revocation request', () => {
    TestBed.inject(SessionLifecycleService).logout();
    expect(auth.logout).not.toHaveBeenCalled();
  });
});
