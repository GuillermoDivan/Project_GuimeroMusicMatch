import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { appEnvironment } from '../../config/app-environment';
import { ChatSummary } from '../../models/chat-summary';
import { MessagePage } from '../../models/message-page';

@Injectable({ providedIn: 'root' })
export class ChatApiService {
  private readonly http = inject(HttpClient);

  getById(chatId: number): Observable<ChatSummary> {
    return this.http.get<ChatSummary>(`${appEnvironment.apiBaseUrl}/chats/${chatId}`);
  }

  list(userId: number, page = 0, size = 20): Observable<{ content: ChatSummary[]; totalPages: number; number: number; last: boolean }> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<{ content: ChatSummary[]; totalPages: number; number: number; last: boolean }>(`${appEnvironment.apiBaseUrl}/chats/users/${userId}`, { params });
  }

  getMessages(chatId: number, page = 0, size = 30): Observable<MessagePage> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<MessagePage>(`${appEnvironment.apiBaseUrl}/chats/${chatId}/messages`, { params });
  }

  markRead(chatId: number): Observable<void> {
    return this.http.patch<void>(`${appEnvironment.apiBaseUrl}/chats/${chatId}/read`, null);
  }

  report(messageId: number, reason: string): Observable<unknown> {
    return this.http.post(`${appEnvironment.apiBaseUrl}/reported-messages`, { messageId, reason });
  }
}
