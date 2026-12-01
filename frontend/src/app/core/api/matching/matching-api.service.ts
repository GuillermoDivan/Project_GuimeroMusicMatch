import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { appEnvironment } from '../../config/app-environment';
import { MatchItem } from '../../models/match-item';
import { PageResponse } from '../../models/page-response';

@Injectable({ providedIn: 'root' })
export class MatchingApiService {
  private readonly http = inject(HttpClient);
  private readonly matchesUrl = `${appEnvironment.apiBaseUrl}/matches`;

  generate(userId: number): Observable<MatchItem[]> {
    return this.http.post<MatchItem[]>(`${appEnvironment.apiBaseUrl}/generatematches/${userId}`, null);
  }

  list(userId: number, page = 0, size = 20): Observable<PageResponse<MatchItem>> {
    const params = new HttpParams().set('page', page).set('size', size).set('sort', 'dateOfMatch,desc');
    return this.http.get<PageResponse<MatchItem>>(`${this.matchesUrl}/users/${userId}`, { params });
  }

  getById(matchId: number): Observable<MatchItem> {
    return this.http.get<MatchItem>(`${this.matchesUrl}/${matchId}`);
  }

  close(matchId: number): Observable<void> {
    return this.http.delete<void>(`${this.matchesUrl}/${matchId}`);
  }

  block(userId: number, matchId: number): Observable<void> {
    return this.http.delete<void>(`${appEnvironment.apiBaseUrl}/users/${userId}/ban/${matchId}`);
  }
}
