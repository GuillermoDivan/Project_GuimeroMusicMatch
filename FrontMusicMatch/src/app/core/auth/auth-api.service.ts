import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { appEnvironment } from '../config/app-environment';
import { AuthSession, LoginRequest, RegisterRequest, RegisterResponse, SpotifyLinkResponse } from '../models/auth.models';

@Injectable({ providedIn: 'root' })
export class AuthApiService {
  private readonly http = inject(HttpClient);
  private readonly usersUrl = `${appEnvironment.apiBaseUrl}/users`;

  login(request: LoginRequest): Observable<AuthSession> {
    return this.http.post<AuthSession>(`${this.usersUrl}/login`, request);
  }

  register(request: RegisterRequest): Observable<RegisterResponse> {
    return this.http.post<RegisterResponse>(`${this.usersUrl}/register`, request);
  }

  linkSpotify(): Observable<SpotifyLinkResponse> {
    return this.http.post<SpotifyLinkResponse>(`${this.usersUrl}/spotify/link`, null, {
      withCredentials: true,
    });
  }
}
