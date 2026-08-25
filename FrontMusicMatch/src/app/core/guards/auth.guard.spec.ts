import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { SessionService } from '../auth/session.service';
import { authGuard } from './auth.guard';

describe('authGuard', () => {
  const router = { createUrlTree: vi.fn(() => ({ redirect: true })) };

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [{ provide: Router, useValue: router }, SessionService] });
    router.createUrlTree.mockClear();
  });

  it('allows an authenticated session', () => {
    TestBed.inject(SessionService).setSession({ token: 'token', userId: 1 });
    expect(TestBed.runInInjectionContext(() => authGuard({} as never, {} as never))).toBe(true);
  });

  it('redirects without an authenticated session', () => {
    expect(TestBed.runInInjectionContext(() => authGuard({} as never, {} as never))).toEqual({ redirect: true });
    expect(router.createUrlTree).toHaveBeenCalledWith(['/auth/login']);
  });
});
