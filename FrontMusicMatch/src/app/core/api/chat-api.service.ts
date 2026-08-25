import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { appEnvironment } from '../config/app-environment';
import { ChatSummary } from '../models/matching.models';

@Injectable({ providedIn: 'root' })
export class ChatApiService {
  private readonly http = inject(HttpClient);

  getById(chatId: number): Observable<ChatSummary> {
    return this.http.get<ChatSummary>(`${appEnvironment.apiBaseUrl}/chats/${chatId}`);
  }
}
