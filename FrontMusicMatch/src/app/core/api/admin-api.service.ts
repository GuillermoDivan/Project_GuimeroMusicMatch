import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { appEnvironment } from '../config/app-environment';
import { MessagePage, ModerationStatus, ReportedMessage } from '../models/matching.models';

@Injectable({ providedIn: 'root' })
export class AdminApiService {
  private readonly http = inject(HttpClient);
  private readonly url = `${appEnvironment.apiBaseUrl}/admin`;

  listReports(page = 0, size = 20): Observable<{ content: ReportedMessage[]; totalPages: number; number: number; last: boolean }> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<{ content: ReportedMessage[]; totalPages: number; number: number; last: boolean }>(`${this.url}/reported-messages`, { params });
  }

  updateStatus(reportId: number, status: ModerationStatus): Observable<ReportedMessage> {
    return this.http.put<ReportedMessage>(`${this.url}/reported-messages/${reportId}/status`, null, { params: { status } });
  }

  inviteAdmin(email: string): Observable<void> {
    return this.http.post<void>(`${this.url}/invitations`, { email });
  }

  auditHistory(chatId: number, page = 0, size = 30): Observable<MessagePage> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<MessagePage>(`${this.url}/chats/${chatId}/messages`, { params });
  }
}
