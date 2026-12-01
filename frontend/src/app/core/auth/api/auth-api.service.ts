import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { map, Observable } from 'rxjs';
import { appEnvironment } from '../../config/app-environment';
import { AuthSession } from '../../models/auth-session';
import { LoginRequest } from '../../models/login-request';
import { RegisterRequest } from '../../models/register-request';
import { RegisterResponse } from '../../models/register-response';
import { SpotifyLinkResponse } from '../../models/spotify-link-response';

@Injectable({ providedIn: 'root' })
export class AuthApiService {
  private readonly http = inject(HttpClient);
  private readonly usersUrl = `${appEnvironment.apiBaseUrl}/users`;

  login(request: LoginRequest): Observable<AuthSession> {
    return this.http.post<{ access: string; refresh: string; userId: number; role: 'USER' | 'ADMIN' }>(`${this.usersUrl}/login`, request)
      .pipe(map((response) => this.toSession(response)));
  }

  refresh(refreshToken: string): Observable<AuthSession> {
    return this.http.post<{ access: string; refresh: string; userId: number; role: 'USER' | 'ADMIN' }>(`${this.usersUrl}/refresh`, { refresh: refreshToken })
      .pipe(map((response) => this.toSession(response)));
  }

  logout(refreshToken: string): Observable<void> {
    return this.http.post<void>(`${this.usersUrl}/logout`, { refresh: refreshToken });
  }

  requestPasswordReset(email: string): Observable<void> {
    return this.http.post<void>(`${this.usersUrl}/password/forgot`, { email });
  }

  resetPassword(token: string, newPassword: string): Observable<void> {
    return this.http.post<void>(`${this.usersUrl}/password/reset`, { token, newPassword });
  }

  acceptAdminInvitation(token: string, name: string, password: string): Observable<void> {
    return this.http.post<void>(`${appEnvironment.apiBaseUrl}/admin/invitations/accept`, { token, name, password });
  }

  register(request: RegisterRequest): Observable<RegisterResponse> {
    return this.http.post<RegisterResponse>(`${this.usersUrl}/register`, request);
  }

  linkSpotify(): Observable<SpotifyLinkResponse> {
    return this.http.post<SpotifyLinkResponse>(`${this.usersUrl}/spotify/link`, null, {
      withCredentials: true,
    });
  }

  private toSession(response: { access: string; refresh: string; userId: number; role: 'USER' | 'ADMIN' }): AuthSession {
    return { token: response.access, refreshToken: response.refresh, userId: response.userId, role: response.role };
  }
}
