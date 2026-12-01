import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { appEnvironment } from '../../config/app-environment';
import { MatchPreferences } from '../../models/match-preferences';
import { MatchPreferencesRequest } from '../../models/match-preferences-request';

@Injectable({ providedIn: 'root' })
export class PreferencesApiService {
  private readonly http = inject(HttpClient);
  private readonly url = `${appEnvironment.apiBaseUrl}/preferences`;

  getByUserId(userId: number): Observable<MatchPreferences> {
    return this.http.get<MatchPreferences>(`${this.url}/id/${userId}`);
  }

  create(userId: number, request: MatchPreferencesRequest): Observable<MatchPreferences> {
    return this.http.post<MatchPreferences>(`${this.url}/${userId}`, request);
  }

  update(userId: number, request: MatchPreferencesRequest): Observable<MatchPreferences> {
    return this.http.put<MatchPreferences>(this.url, { userId, ...request });
  }
}
