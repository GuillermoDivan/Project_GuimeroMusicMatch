import { DatePipe } from '@angular/common';
import {
  Component,
  ElementRef,
  OnDestroy,
  OnInit,
  ViewChild,
  inject,
  signal,
  ChangeDetectionStrategy,
} from '@angular/core';
import { Subscription } from 'rxjs';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ChatApiService } from '../../../core/api/chat/chat-api.service';
import { ChatRealtimeService } from '../../../core/api/chat/chat-realtime.service';
import { MatchingApiService } from '../../../core/api/matching/matching-api.service';
import { SessionService } from '../../../core/auth/session/session.service';
import { profileImageUrl } from '../../../core/models/profile-image';
import { ChatMessage } from '../../../core/models/chat-message';
import { ChatSummary } from '../../../core/models/chat-summary';
import { MessagePage } from '../../../core/models/message-page';
import { DisplayMessage } from './display-message';
import { BrandComponent } from '../../../shared/brand/brand.component';


@Component({
  selector: 'app-chat-detail',
  imports: [BrandComponent, RouterLink, FormsModule, DatePipe],
  templateUrl: './chat-detail.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './chat-detail.component.scss',
})
export class ChatDetailComponent implements OnInit, OnDestroy {
  @ViewChild('historyPanel') private historyPanel?: ElementRef<HTMLElement>;
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly chatApi = inject(ChatApiService);
  private readonly realtime = inject(ChatRealtimeService);
  private readonly matchingApi = inject(MatchingApiService);
  protected readonly session = inject(SessionService);
  protected readonly chat = signal<ChatSummary | null>(null);
  protected readonly messages = signal<DisplayMessage[]>([]);
  protected readonly loading = signal(true);
  protected readonly historyLoading = signal(false);
  protected readonly hasOlder = signal(true);
  protected readonly errorMessage = signal('');
  protected readonly readError = signal('');
  protected readonly connectionState = this.realtime.state;
  protected draft = '';
  private chatId = 0;
  private historyPage = 0;
  private previousScrollHeight = 0;
  private optimisticId = 0;
  private requestedPage: number | null = null;
  private requests = new Subscription();
  private active = false;
  private readonly unread = new Set<number>();
  private reading = false;
  private readonly visibilityChanged = () => this.retryRead();
  private readonly subscriptions = [
    this.realtime.messages.subscribe((message) => this.receive(message)),
    this.realtime.histories.subscribe((page) => {
      if (this.active) this.acceptHistory(page);
    }),
    this.realtime.errors.subscribe((message) => {
      this.errorMessage.set(message);
      // Una página REST en curso no depende del canal STOMP ni cambia de índice.
      this.messages.update((current) =>
        current.map((item) => (item.pending ? { ...item, failed: true } : item)),
      );
    }),
    this.session.invalidated.subscribe(() => {
      this.active = false;
      this.requests.unsubscribe();
      this.messages.set([]);
      this.historyLoading.set(false);
    }),
  ];

  ngOnInit(): void {
    document.addEventListener('visibilitychange', this.visibilityChanged);
    this.subscriptions.push(this.route.paramMap.subscribe(() => this.open()));
  }

  private open(): void {
    this.requests.unsubscribe();
    this.requests = new Subscription();
    this.realtime.disconnect();
    this.active = !!this.session.userId();
    if (!this.active) return;
    this.messages.set([]);
    this.chat.set(null);
    this.unread.clear();
    this.readConfirmed.clear();
    this.reading = false;
    this.readError.set('');
    this.errorMessage.set('');
    this.loading.set(true);
    this.historyPage = 0;
    this.requestedPage = null;
    this.historyLoading.set(false);
    this.chatId = Number(this.route.snapshot.paramMap.get('id'));
    if (!Number.isInteger(this.chatId) || this.chatId < 1) {
      this.errorMessage.set('La conversación solicitada no es válida.');
      this.loading.set(false);
      return;
    }
    this.requests.add(this.chatApi.getById(this.chatId).subscribe({
      next: (chat) => {
        this.chat.set(chat);
        this.requests.add(this.chatApi.getMessages(this.chatId).subscribe({
          next: (page) => {
            this.acceptHistory(page);
            this.loading.set(false);
            setTimeout(() => this.scrollToEnd());
            this.realtime.connect(this.chatId);
          },
          error: () => {
            this.errorMessage.set('No pudimos cargar el historial.');
            this.loading.set(false);
          },
        }));
      },
      error: () => {
        this.errorMessage.set('No pudimos abrir esta conversación.');
        this.loading.set(false);
      },
    }));
  }

  ngOnDestroy(): void {
    document.removeEventListener('visibilitychange', this.visibilityChanged);
    this.active = false;
    this.requests.unsubscribe();
    this.subscriptions.forEach((subscription) => subscription.unsubscribe());
    this.realtime.disconnect();
  }

  protected send(): void {
    const content = this.draft.trim();
    const authorId = this.session.userId();
    if (!content || !authorId || !this.chatId || !this.active) return;
    if (!this.realtime.send(this.chatId, content)) {
      this.errorMessage.set('El chat no está disponible para enviar. Conservamos tu borrador; vuelve a abrir la conversación para reintentar.');
      return;
    }
    const optimistic: DisplayMessage = {
      messageId: --this.optimisticId,
      chatId: this.chatId,
      authorId,
      content,
      createdAt: new Date().toISOString(),
      deliveryStatus: 'SENT',
      deliveredAt: null,
      readAt: null,
      pending: true,
      afterId: Math.max(0, ...this.messages().map(message => message.messageId)),
    };
    this.messages.update((current) => [...current, optimistic]);
    this.draft = '';
  }

  protected loadOlder(): void {
    if (!this.active || !this.hasOlder() || this.historyLoading()) return;
    this.historyLoading.set(true);
    this.previousScrollHeight = this.historyPanel?.nativeElement.scrollHeight ?? 0;
    const page = this.historyPage + 1;
    this.requestedPage = page;
    // REST ya disponible: también acepta/reintenta páginas sin canal STOMP.
    this.requests.add(this.chatApi.getMessages(this.chatId, page, 30).subscribe({
      next: result => this.acceptHistory(result),
      error: () => {
        this.requestedPage = null;
        this.historyLoading.set(false);
        this.errorMessage.set('No pudimos cargar los mensajes anteriores. Puedes reintentar.');
      },
    }));
  }

  protected onHistoryScroll(event: Event): void {
    if ((event.target as HTMLElement).scrollTop <= 12) this.loadOlder();
  }

  protected report(message: DisplayMessage): void {
    const reason = window.prompt('¿Por qué quieres reportar este mensaje?');
    if (!reason?.trim()) return;
    this.requests.add(this.chatApi.report(message.messageId, reason.trim()).subscribe({
      next: () =>
        this.errorMessage.set('Reporte enviado. Gracias por ayudarnos a cuidar la conversación.'),
      error: () => this.errorMessage.set('No pudimos enviar el reporte.'),
    }));
  }

  protected block(): void {
    const userId = this.session.userId();
    const matchId = this.chat()?.matchId;
    if (!userId || !matchId || !window.confirm('¿Bloquear a esta persona? El chat se cerrará.'))
      return;
    this.requests.add(this.matchingApi.block(userId, matchId).subscribe({
      next: () => void this.router.navigate(['/matches']),
      error: () => this.errorMessage.set('No pudimos bloquear este perfil.'),
    }));
  }

  protected isMine(message: DisplayMessage): boolean {
    return message.authorId === this.session.userId();
  }
  protected statusLabel(message: DisplayMessage): string {
    if (message.failed) return 'no enviado';
    if (message.pending) return 'enviando';
    if (message.deliveryStatus === 'READ') return 'leído';
    if (message.deliveryStatus === 'DELIVERED') return 'entregado';
    return 'enviado';
  }
  protected readonly imageUrl = profileImageUrl;

  private receive(message: ChatMessage): void {
    if (!this.active || message.chatId !== this.chatId) return;
    this.upsert(message);
    this.realtime.confirmDelivered(message);
    this.rememberUnread(message);
    this.retryRead();
  }

  private upsert(message: ChatMessage): void {
    const current = [...this.messages()];
    const index = current.findIndex(item => item.messageId === message.messageId);
    if (index >= 0) {
      const ranks = { SENT: 0, DELIVERED: 1, READ: 2 };
      const old = current[index];
      current[index] = ranks[message.deliveryStatus] >= ranks[old.deliveryStatus]
        ? { ...message, deliveredAt: message.deliveredAt ?? old.deliveredAt, readAt: message.readAt ?? old.readAt }
        : old;
    } else {
      // Un ID confirmado se consume una sola vez; textos iguales no son IDs.
      const pending = current.findIndex(item => item.pending && item.authorId === message.authorId && item.content === message.content && message.messageId > (item.afterId ?? 0));
      if (pending >= 0) current[pending] = message;
      else current.push(message);
    }
    current.sort((a, b) => Date.parse(a.createdAt) - Date.parse(b.createdAt) || a.messageId - b.messageId);
    this.messages.set(current);
  }

  private acceptHistory(page: MessagePage): void {
    for (const message of page.content) {
      if (message.chatId !== this.chatId) continue;
      this.upsert(message);
      this.rememberUnread(message);
      this.realtime.confirmDelivered(message);
    }
    // Recovery0 fusiona contenido, pero no confirma ni libera una REST anterior en curso.
    if (page.number === this.requestedPage || (page.number === 0 && this.historyPage === 0 && this.requestedPage === null)) {
      this.historyPage = page.number;
      this.hasOlder.set(!page.last);
      this.requestedPage = null;
      this.historyLoading.set(false);
    }
    this.retryRead();
    setTimeout(() => { if (this.active) page.number ? this.restoreScrollAfterPrepend() : this.scrollToEnd(); });
  }

  private rememberUnread(message: ChatMessage): void {
    if (message.authorId !== this.session.userId() && !message.readAt && !this.readConfirmed.has(message.messageId)) this.unread.add(message.messageId);
  }

  private readonly readConfirmed = new Set<number>();

  protected retryRead(): void {
    if (!this.active || document.hidden || this.reading || !this.unread.size) return;
    const ids = [...this.unread];
    this.reading = true;
    this.readError.set('');
    this.requests.add(this.chatApi.markRead(this.chatId).subscribe({
      next: () => {
        ids.forEach(id => { this.unread.delete(id); this.readConfirmed.add(id); });
        this.reading = false;
        this.retryRead();
      },
      error: () => {
        this.reading = false;
        this.readError.set('No pudimos marcar los mensajes como leídos.');
      },
    }));
  }

  private scrollToEnd(): void {
    const panel = this.historyPanel?.nativeElement;
    if (panel) panel.scrollTop = panel.scrollHeight;
  }

  private restoreScrollAfterPrepend(): void {
    const panel = this.historyPanel?.nativeElement;
    if (panel) panel.scrollTop = panel.scrollHeight - this.previousScrollHeight;
  }
}
