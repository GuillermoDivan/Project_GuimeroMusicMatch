import { Injectable, inject } from '@angular/core';
import { Client, IMessage, StompSubscription } from '@stomp/stompjs';
import { Subject } from 'rxjs';
import { appEnvironment } from '../config/app-environment';
import { SessionService } from '../auth/session.service';
import { ChatMessage, MessagePage } from '../models/matching.models';

interface PendingMessage {
  chatId: number;
  content: string;
}

@Injectable({ providedIn: 'root' })
export class ChatRealtimeService {
  private readonly session = inject(SessionService);
  private client: Client | null = null;
  private subscriptions: StompSubscription[] = [];
  private pendingMessages: PendingMessage[] = [];

  readonly messages = new Subject<ChatMessage>();
  readonly histories = new Subject<MessagePage>();
  readonly errors = new Subject<string>();

  connect(chatId: number): void {
    this.disconnect();
    const token = this.session.token();
    if (!token) {
      this.errors.next('Tu sesión no está disponible.');
      return;
    }

    const brokerUrl = appEnvironment.apiBaseUrl.replace(/^http/, 'ws') + '/ws/websocket';
    const client = new Client({
      brokerURL: brokerUrl,
      connectHeaders: { Authorization: `Bearer ${token}` },
      reconnectDelay: 4000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
    });
    client.onConnect = () => {
      this.subscriptions.push(
        client.subscribe(`/topic/chat/${chatId}`, (message) => this.emitMessage(message)),
        client.subscribe('/user/queue/history', (message) => this.emitHistory(message)),
      );
      this.flushPendingMessages();
      this.requestHistory(chatId, 0, 30);
    };
    client.onStompError = () => this.errors.next('La conexión del chat devolvió un error.');
    client.onWebSocketError = () => this.errors.next('No pudimos conectar el chat en tiempo real.');
    this.client = client;
    client.activate();
  }

  requestHistory(chatId: number, page: number, size: number): void {
    if (!this.client?.connected) return;
    this.client.publish({
      destination: `/app/history/${chatId}`,
      body: JSON.stringify({ page, size }),
    });
  }

  send(chatId: number, content: string): void {
    if (!this.client?.connected) {
      this.pendingMessages.push({ chatId, content });
      return;
    }
    this.publishMessage(chatId, content);
  }

  confirmDelivered(message: ChatMessage): void {
    if (!this.client?.connected) return;
    this.client.publish({
      destination: `/app/delivered/${message.chatId}/${message.messageId}`,
      body: '',
    });
  }

  disconnect(): void {
    this.subscriptions.forEach((subscription) => subscription.unsubscribe());
    this.subscriptions = [];
    void this.client?.deactivate();
    this.client = null;
  }

  private emitMessage(message: IMessage): void {
    try {
      const parsed = JSON.parse(message.body) as ChatMessage;
      this.messages.next(parsed);
    }
    catch { this.errors.next('Recibimos un mensaje inválido.'); }
  }

  private emitHistory(message: IMessage): void {
    try { this.histories.next(JSON.parse(message.body) as MessagePage); }
    catch { this.errors.next('Recibimos un historial inválido.'); }
  }

  private flushPendingMessages(): void {
    if (!this.client?.connected) return;
    const pending = [...this.pendingMessages];
    this.pendingMessages = [];
    pending.forEach(({ chatId, content }) => this.publishMessage(chatId, content));
  }

  private publishMessage(chatId: number, content: string): void {
    if (!this.client?.connected) {
      this.pendingMessages.push({ chatId, content });
      return;
    }
    this.client.publish({ destination: `/app/send/${chatId}`, body: JSON.stringify({ content }) });
  }
}
