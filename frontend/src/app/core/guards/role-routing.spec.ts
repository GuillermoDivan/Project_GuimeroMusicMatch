import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, Routes } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { SessionService } from '../auth/session/session.service';
import { authGuard } from './auth.guard';
import { adminGuard } from './admin.guard';
import { guestGuard } from './guest.guard';
import { userGuard } from './user.guard';

@Component({ template: '<p>Route reached</p>' })
class RouteStub {}

// Isolate real guard compositions with TestBed pages; Playwright covers production routes/pages.
describe('role routing', () => {
  const userPaths = ['/onboarding', '/matches', '/matches/1', '/chats', '/chats/1', '/profile'];
  const guestPaths = ['/', '/auth/login', '/auth/registro', '/auth/forgot-password', '/auth/reset-password', '/auth/admin-invitation'];
  const routes: Routes = [
    ...guestPaths.map((path) => ({ path: path.slice(1), pathMatch: 'full' as const, canActivate: [guestGuard], component: RouteStub })),
    ...userPaths.map((path) => ({ path: path.slice(1), canActivate: [authGuard, userGuard], component: RouteStub })),
    { path: 'admin/reports', canActivate: [authGuard, adminGuard], component: RouteStub },
  ];

  beforeEach(() => localStorage.clear());
  afterEach(() => localStorage.clear());

  async function navigate(path: string, role?: 'USER' | 'ADMIN', restored = false) {
    const session = { token: 'test-access', refreshToken: 'test-refresh', userId: 7, role: role! };
    if (role && restored) localStorage.setItem('musicmatch.session', JSON.stringify(session));
    TestBed.configureTestingModule({
      providers: [provideRouter(routes)],
    });
    if (role && !restored) TestBed.inject(SessionService).setSession(session);
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(path);
    return TestBed.inject(Router).url;
  }

  for (const restored of [false, true]) {
    for (const path of userPaths) {
      it(`redirects ADMIN from ${path} (${restored ? 'restored' : 'active'})`, async () => {
        expect(await navigate(path, 'ADMIN', restored)).toBe('/admin/reports');
      });
    }
    for (const path of guestPaths) {
      it(`redirects ADMIN guest route ${path} (${restored ? 'restored' : 'active'})`, async () => {
        expect(await navigate(path, 'ADMIN', restored)).toBe('/admin/reports');
      });
    }
  }

  for (const path of userPaths) {
    it(`preserves USER access to ${path}`, async () => expect(await navigate(path, 'USER')).toBe(path));
    it(`requires login for ${path}`, async () => expect(await navigate(path)).toBe('/auth/login'));
  }
  it('allows ADMIN administration', async () => expect(await navigate('/admin/reports', 'ADMIN')).toBe('/admin/reports'));
  it('denies USER administration', async () => expect(await navigate('/admin/reports', 'USER')).toBe('/matches'));
  it('requires login for administration', async () => expect(await navigate('/admin/reports')).toBe('/auth/login'));
  it('preserves USER guest redirect', async () => expect(await navigate('/auth/login', 'USER', true)).toBe('/onboarding'));
  it('requires a USER even when the USER guard is invoked without the session guard', () => {
    TestBed.configureTestingModule({ providers: [provideRouter(routes)] });
    const result = TestBed.runInInjectionContext(() => userGuard({} as never, {} as never));
    expect(TestBed.inject(Router).serializeUrl(result as ReturnType<Router['createUrlTree']>)).toBe('/auth/login');
  });
});
