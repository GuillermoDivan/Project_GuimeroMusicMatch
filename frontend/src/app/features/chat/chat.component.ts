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
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ChatApiService } from '../../core/api/chat-api.service';
import { ChatRealtimeService } from '../../core/api/chat-realtime.service';
import { MatchingApiService } from '../../core/api/matching-api.service';
import { SessionService } from '../../core/auth/session.service';
import { appEnvironment } from '../../core/config/app-environment';
import { ChatMessage, ChatSummary } from '../../core/models/matching.models';
import { BrandComponent } from '../../shared/brand/brand.component';

type DisplayMessage = ChatMessage & { pending?: boolean; failed?: boolean };

@Component({
  selector: 'app-chat',
  imports: [BrandComponent, RouterLink, FormsModule, DatePipe],
  templateUrl: './chat.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './chat.component.scss',
})
export class ChatComponent implements OnInit, OnDestroy {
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
  protected draft = '';
  private chatId = 0;
  private historyPage = 0;
  private previousScrollHeight = 0;
  private readonly subscriptions = [
    this.realtime.messages.subscribe((message) => this.receive(message)),
    this.realtime.histories.subscribe((page) => {
      if (page.number === 0 && !this.messages().length) {
        this.messages.set(page.content);
        setTimeout(() => this.scrollToEnd());
      } else if (page.number > 0) {
        this.messages.update((current) => this.merge(page.content, current));
        setTimeout(() => this.restoreScrollAfterPrepend());
      }
      this.hasOlder.set(!page.last);
      this.historyLoading.set(false);
    }),
    this.realtime.errors.subscribe((message) => {
      this.errorMessage.set(message);
      this.messages.update((current) =>
        current.map((item) => (item.pending ? { ...item, failed: true } : item)),
      );
    }),
  ];

  ngOnInit(): void {
    this.chatId = Number(this.route.snapshot.paramMap.get('id'));
    if (!Number.isInteger(this.chatId) || this.chatId < 1) {
      this.errorMessage.set('La conversación solicitada no es válida.');
      this.loading.set(false);
      return;
    }
    this.chatApi.getById(this.chatId).subscribe({
      next: (chat) => {
        this.chat.set(chat);
        this.chatApi.getMessages(this.chatId).subscribe({
          next: (page) => {
            this.messages.set(page.content);
            this.hasOlder.set(!page.last);
            this.loading.set(false);
            this.chatApi.markRead(this.chatId).subscribe();
            setTimeout(() => this.scrollToEnd());
            this.realtime.connect(this.chatId);
          },
          error: () => {
            this.errorMessage.set('No pudimos cargar el historial.');
            this.loading.set(false);
          },
        });
      },
      error: () => {
        this.errorMessage.set('No pudimos abrir esta conversación.');
        this.loading.set(false);
      },
    });
  }

  ngOnDestroy(): void {
    this.subscriptions.forEach((subscription) => subscription.unsubscribe());
    this.realtime.disconnect();
  }

  protected send(): void {
    const content = this.draft.trim();
    const authorId = this.session.userId();
    if (!content || !authorId || !this.chatId) return;
    const optimistic: DisplayMessage = {
      messageId: -Date.now(),
      chatId: this.chatId,
      authorId,
      content,
      createdAt: new Date().toISOString(),
      deliveryStatus: 'SENT',
      deliveredAt: null,
      readAt: null,
      pending: true,
    };
    this.messages.update((current) => [...current, optimistic]);
    this.draft = '';
    this.realtime.send(this.chatId, content);
  }

  protected loadOlder(): void {
    if (!this.hasOlder() || this.historyLoading()) return;
    this.historyLoading.set(true);
    this.previousScrollHeight = this.historyPanel?.nativeElement.scrollHeight ?? 0;
    this.historyPage += 1;
    this.realtime.requestHistory(this.chatId, this.historyPage, 30);
  }

  protected onHistoryScroll(event: Event): void {
    if ((event.target as HTMLElement).scrollTop <= 12) this.loadOlder();
  }

  protected report(message: DisplayMessage): void {
    const reason = window.prompt('¿Por qué quieres reportar este mensaje?');
    if (!reason?.trim()) return;
    this.chatApi.report(message.messageId, reason.trim()).subscribe({
      next: () =>
        this.errorMessage.set('Reporte enviado. Gracias por ayudarnos a cuidar la conversación.'),
      error: () => this.errorMessage.set('No pudimos enviar el reporte.'),
    });
  }

  protected block(): void {
    const userId = this.session.userId();
    const matchId = this.chat()?.matchId;
    if (!userId || !matchId || !window.confirm('¿Bloquear a esta persona? El chat se cerrará.'))
      return;
    this.matchingApi.block(userId, matchId).subscribe({
      next: () => void this.router.navigate(['/matches']),
      error: () => this.errorMessage.set('No pudimos bloquear este perfil.'),
    });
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
  protected imageUrl(photo: string | null): string {
    return photo?.startsWith('/')
      ? `${appEnvironment.apiBaseUrl}${photo}`
      : photo || '/default-avatar.svg';
  }

  private receive(message: ChatMessage): void {
    if (message.authorId !== this.session.userId()) this.realtime.confirmDelivered(message);
    const pending = this.messages().find(
      (item) =>
        item.pending && item.content === message.content && item.authorId === message.authorId,
    );
    if (pending) {
      this.messages.update((current) =>
        current.map((item) => (item.messageId === pending.messageId ? message : item)),
      );
      return;
    }
    if (!this.messages().some((item) => item.messageId === message.messageId))
      this.messages.update((current) => [...current, message]);
  }

  private merge(older: ChatMessage[], current: DisplayMessage[]): DisplayMessage[] {
    const existing = new Set(current.map((message) => message.messageId));
    return [...older.filter((message) => !existing.has(message.messageId)), ...current];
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
