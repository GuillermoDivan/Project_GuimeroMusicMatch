import { provideHttpClient, withXhr } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { appEnvironment } from '../../config/app-environment';
import { AuthApiService } from './auth-api.service';

describe('AuthApiService', () => {
  let service: AuthApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withXhr()), provideHttpClientTesting()],
    });
    service = TestBed.inject(AuthApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('maps login and refresh responses to complete sessions', async () => {
    const login = firstValueFrom(
      service.login({ email: 'user@example.com', password: 'password' }),
    );
    const loginRequest = http.expectOne(`${appEnvironment.apiBaseUrl}/users/login`);
    expect(loginRequest.request.method).toBe('POST');
    loginRequest.flush({ access: 'access', refresh: 'refresh', userId: 4, role: 'ADMIN' });
    await expect(login).resolves.toEqual({
      token: 'access',
      refreshToken: 'refresh',
      userId: 4,
      role: 'ADMIN',
    });

    const refresh = firstValueFrom(service.refresh('old-refresh'));
    const refreshRequest = http.expectOne(`${appEnvironment.apiBaseUrl}/users/refresh`);
    expect(refreshRequest.request.body).toEqual({ refresh: 'old-refresh' });
    refreshRequest.flush({
      access: 'new-access',
      refresh: 'new-refresh',
      userId: 4,
      role: 'ADMIN',
    });
    await expect(refresh).resolves.toEqual({
      token: 'new-access',
      refreshToken: 'new-refresh',
      userId: 4,
      role: 'ADMIN',
    });
  });

  it('calls registration, logout, recovery, invitation and Spotify linking endpoints', async () => {
    const register = firstValueFrom(
      service.register({
        name: 'Name',
        email: 'user@example.com',
        password: 'password',
        birthdate: '2000-01-01',
        photo: '/avatar.svg',
        gender: 'OTRX',
        pronouns: 'they',
        description: 'Description',
      }),
    );
    http.expectOne(`${appEnvironment.apiBaseUrl}/users/register`).flush({ userId: 8 });
    await expect(register).resolves.toEqual({ userId: 8 });

    const logout = firstValueFrom(service.logout('refresh'));
    http.expectOne(`${appEnvironment.apiBaseUrl}/users/logout`).flush(null);
    await expect(logout).resolves.toBeNull();

    const forgot = firstValueFrom(service.requestPasswordReset('user@example.com'));
    http.expectOne(`${appEnvironment.apiBaseUrl}/users/password/forgot`).flush(null);
    await expect(forgot).resolves.toBeNull();

    const reset = firstValueFrom(service.resetPassword('token', 'new-password'));
    http.expectOne(`${appEnvironment.apiBaseUrl}/users/password/reset`).flush(null);
    await expect(reset).resolves.toBeNull();

    const invitation = firstValueFrom(service.acceptAdminInvitation('invite', 'Admin', 'password'));
    http.expectOne(`${appEnvironment.apiBaseUrl}/admin/invitations/accept`).flush(null);
    await expect(invitation).resolves.toBeNull();

    const link = firstValueFrom(service.linkSpotify());
    const linkRequest = http.expectOne(`${appEnvironment.apiBaseUrl}/users/spotify/link`);
    expect(linkRequest.request.withCredentials).toBe(true);
    linkRequest.flush({ authorizationPath: '/oauth/spotify' });
    await expect(link).resolves.toEqual({ authorizationPath: '/oauth/spotify' });
  });
});
