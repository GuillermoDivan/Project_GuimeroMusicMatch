import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ChatApiService } from '../../core/api/chat-api.service';
import { ChatSummary } from '../../core/models/matching.models';
import { BrandComponent } from '../../shared/brand/brand.component';

@Component({ selector: 'app-chat-placeholder', imports: [BrandComponent, RouterLink], templateUrl: './chat-placeholder.component.html', styleUrl: './chat-placeholder.component.scss' })
export class ChatPlaceholderComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly chatApi = inject(ChatApiService);
  protected readonly chat = signal<ChatSummary | null>(null);
  protected readonly errorMessage = signal('');

  ngOnInit(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    if (!Number.isInteger(id) || id < 1) { this.errorMessage.set('La conversación solicitada no es válida.'); return; }
    this.chatApi.getById(id).subscribe({ next: (chat) => this.chat.set(chat), error: () => this.errorMessage.set('No pudimos abrir esta conversación.') });
  }
}
