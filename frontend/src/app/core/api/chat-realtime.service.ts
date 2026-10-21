import { Injectable, inject, signal } from '@angular/core';
import { Client } from '@stomp/stompjs';
import { Subject, firstValueFrom } from 'rxjs';
import { appEnvironment } from '../config/app-environment';
import { SessionService } from '../auth/session.service';
import { SessionLifecycleService } from '../auth/session-lifecycle.service';
import { ChatMessage, MessagePage } from '../models/matching.models';

interface ChatContext {
  client: Client;
  chatId: number;
  userId: number;
  generation: number;
  pending: string[];
  delivered: Set<number>;
}

@Injectable({ providedIn: 'root' })
export class ChatRealtimeService {
  private readonly session = inject(SessionService);
  private readonly lifecycle = inject(SessionLifecycleService);
  private context?: ChatContext;
  readonly state = signal<'connected' | 'reconnecting' | 'unavailable'>('unavailable');
  readonly messages = new Subject<ChatMessage>();
  readonly histories = new Subject<MessagePage>();
  readonly errors = new Subject<string>();

  constructor() {
    this.session.invalidated.subscribe(() => this.disconnect());
  }

  connect(chatId: number): void {
    this.disconnect();
    const userId = this.session.userId();
    if (!userId) { this.errors.next('Tu sesión no está disponible.'); return; }
    const client = new Client({
      brokerURL: appEnvironment.apiBaseUrl.replace(/^http/, 'ws') + '/ws/websocket',
      reconnectDelay: 4000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
    });
    const context: ChatContext = { client, chatId, userId, generation: this.session.generation(), pending: [], delivered: new Set() };
    this.context = context;
    this.state.set('reconnecting');
    client.beforeConnect = async () => {
      if (!this.current(context)) return;
      try {
        const token = await firstValueFrom(this.lifecycle.credential(context.generation));
        if (!this.current(context)) return;
        client.connectHeaders = { Authorization: `Bearer ${token}` };
      } catch {
        if (!this.current(context)) return;
        this.errors.next('Tu sesión no está disponible para conectar el chat.');
        this.disconnect();
      }
    };
    client.onConnect = () => {
      if (!this.current(context)) return;
      client.subscribe(`/topic/chat/${chatId}`, frame => {
        if (!this.current(context)) return;
        try {
          const message = JSON.parse(frame.body) as ChatMessage;
          if (message.chatId === chatId) this.messages.next(message);
        } catch { this.errors.next('Recibimos un mensaje inválido.'); }
      });
      client.subscribe('/user/queue/history', frame => {
        if (!this.current(context)) return;
        try {
          const page = JSON.parse(frame.body) as MessagePage;
          if (page.content.every(message => message.chatId === chatId)) this.histories.next(page);
        } catch { this.errors.next('Recibimos un historial inválido.'); }
      });
      this.state.set('connected');
      const pending = context.pending.splice(0);
      pending.forEach(content => this.send(chatId, content));
      this.requestHistory(chatId, 0, 30);
    };
    client.onWebSocketClose = () => {
      if (this.current(context)) this.state.set('reconnecting');
    };
    client.onWebSocketError = () => {
      if (!this.current(context)) return;
      this.state.set('reconnecting');
      this.errors.next('No pudimos conectar el chat en tiempo real.');
    };
    client.onStompError = () => {
      if (!this.current(context)) return;
      this.errors.next('La conexión del chat devolvió un error. Vuelve a abrir la conversación.');
      this.disconnect();
    };
    client.activate();
  }

  requestHistory(chatId: number, page: number, size: number): boolean {
    const context = this.context;
    if (!context || !this.current(context) || context.chatId !== chatId || !context.client.connected) return false;
    context.client.publish({ destination: `/app/history/${chatId}`, body: JSON.stringify({ page, size }) });
    return true;
  }

  send(chatId: number, content: string): boolean {
    const context = this.context;
    if (!context || !this.current(context) || context.chatId !== chatId) return false;
    if (!context.client.connected) { context.pending.push(content); return true; }
    context.client.publish({ destination: `/app/send/${chatId}`, body: JSON.stringify({ content }) });
    return true;
  }

  confirmDelivered(message: ChatMessage): void {
    const context = this.context;
    if (!context || !this.current(context) || !context.client.connected || message.chatId !== context.chatId || message.authorId === context.userId || message.deliveryStatus !== 'SENT' || context.delivered.has(message.messageId)) return;
    context.delivered.add(message.messageId);
    context.client.publish({ destination: `/app/delivered/${message.chatId}/${message.messageId}`, body: '' });
  }

  disconnect(): void {
    const old = this.context;
    this.context = undefined;
    this.state.set('unavailable');
    if (old) {
      old.pending = [];
      void old.client.deactivate();
    }
  }

  private current(context: ChatContext): boolean {
    return this.context === context && context.generation === this.session.generation() && context.userId === this.session.userId();
  }
}
