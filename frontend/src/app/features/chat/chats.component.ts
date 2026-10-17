import { Component, OnInit, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ChatApiService } from '../../core/api/chat-api.service';
import { SessionService } from '../../core/auth/session.service';
import { ChatSummary } from '../../core/models/matching.models';
import { BrandComponent } from '../../shared/brand/brand.component';

@Component({
  selector: 'app-chats',
  imports: [BrandComponent, RouterLink, DatePipe],
  templateUrl: './chats.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './chats.component.scss',
})
export class ChatsComponent implements OnInit {
  private readonly chatApi = inject(ChatApiService);
  private readonly session = inject(SessionService);
  protected readonly chats = signal<ChatSummary[]>([]);
  protected readonly loading = signal(true);
  protected readonly errorMessage = signal('');
  protected readonly page = signal(0);
  protected readonly hasNext = signal(false);

  ngOnInit(): void {
    this.load(0);
  }

  protected load(page: number): void {
    const userId = this.session.userId();
    if (!userId) return;
    this.loading.set(true);
    this.errorMessage.set('');
    this.chatApi.list(userId, page).subscribe({
      next: (result) => {
        this.chats.set(result.content ?? []);
        this.page.set(result.number);
        this.hasNext.set(!result.last);
        this.loading.set(false);
      },
      error: () => {
        this.errorMessage.set('No pudimos cargar tus conversaciones.');
        this.loading.set(false);
      },
    });
  }

  protected other(chat: ChatSummary) {
    return chat.sender.userId === this.session.userId() ? chat.receiver : chat.sender;
  }
}
