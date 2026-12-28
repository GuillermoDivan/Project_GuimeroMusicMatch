import { Component, DestroyRef, OnInit, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Subscription } from 'rxjs';
import { AdminApiService } from '../../core/api/admin/admin-api.service';
import { ReportPage } from '../../core/models/report-page';
import { MessagePage } from '../../core/models/message-page';
import { ModerationStatus } from '../../core/models/moderation-status';
import { ReportedMessage } from '../../core/models/reported-message';
import { BrandComponent } from '../../shared/brand/brand.component';
import { SessionLifecycleService } from '../../core/auth/session/session-lifecycle.service';

@Component({
  selector: 'app-admin-reports',
  imports: [BrandComponent, DatePipe, FormsModule],
  templateUrl: './reports.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './reports.component.scss',
})
export class AdminReportsComponent implements OnInit {
  protected readonly lifecycle = inject(SessionLifecycleService);
  private readonly adminApi = inject(AdminApiService);
  private readonly destroyRef = inject(DestroyRef);
  private reportsRequest?: Subscription;
  private historyRequest?: Subscription;
  private reportsVersion = 0;
  protected readonly reportsPage = signal<ReportPage | null>(null);
  protected readonly reportsIndex = signal(0);
  protected readonly auditMessages = signal<MessagePage | null>(null);
  protected readonly historyIndex = signal(0);
  protected readonly selectedChatId = signal<number | null>(null);
  protected readonly historyLoading = signal(false);
  protected readonly historyError = signal('');
  protected readonly loading = signal(true);
  protected readonly errorMessage = signal('');
  protected readonly updating = signal<Record<number, boolean>>({});
  protected readonly updateErrors = signal<Record<number, string>>({});
  protected readonly statuses: ModerationStatus[] = [
    'PENDING',
    'IN_REVIEW',
    'DISMISSED',
    'ACTIONED',
  ];
  protected readonly statusLabels: Record<ModerationStatus, string> = {
    PENDING: 'Pendiente',
    IN_REVIEW: 'En revisión',
    DISMISSED: 'Descartado',
    ACTIONED: 'Con medidas tomadas',
  };
  protected inviteEmail = '';
  protected readonly inviteNotice = signal('');

  ngOnInit(): void {
    this.load();
  }

  protected load(page = this.reportsIndex()): void {
    this.reportsRequest?.unsubscribe();
    this.reportsVersion++;
    this.reportsIndex.set(page);
    this.reportsPage.set(null);
    this.errorMessage.set('');
    this.updating.set({});
    this.updateErrors.set({});
    this.loading.set(true);
    this.reportsRequest = this.adminApi.listReports(page, 20).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (page) => {
        this.reportsPage.set(page);
        this.loading.set(false);
      },
      error: () => {
        this.errorMessage.set('No tienes acceso o no pudimos cargar los reportes.');
        this.loading.set(false);
      },
    });
  }

  protected moveReports(delta: number): void {
    const page = this.reportsPage();
    const target = this.reportsIndex() + delta;
    if (this.loading() || !page || target < 0 || target >= page.totalPages) return;
    this.load(target);
  }

  protected update(report: ReportedMessage, event: Event): void {
    const select = event.target as HTMLSelectElement;
    const status = select.value as ModerationStatus;
    // El control siempre representa el último estado confirmado, no la intención local.
    select.value = report.status;
    const id = report.reportedMessageId;
    if (this.updating()[id] || status === report.status) return;
    const version = this.reportsVersion;
    this.updating.update((items) => ({ ...items, [id]: true }));
    this.updateErrors.update((items) => ({ ...items, [id]: '' }));
    this.adminApi
      .updateStatus(id, status)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (updated) => {
          if (version !== this.reportsVersion) return;
          this.reportsPage.update((page) => page && ({
            ...page,
            content: page.content.map((item) => item.reportedMessageId === id ? updated : item),
          }));
          this.updating.update((items) => ({ ...items, [id]: false }));
        },
        error: () => {
          if (version !== this.reportsVersion) return;
          this.updating.update((items) => ({ ...items, [id]: false }));
          this.updateErrors.update((items) => ({ ...items, [id]: 'No pudimos actualizar el reporte. Vuelve a seleccionar el estado para reintentar.' }));
        },
      });
  }

  protected history(report: ReportedMessage): void {
    this.selectedChatId.set(report.chat.chatId);
    this.loadHistory(0);
  }

  protected moveHistory(delta: number): void {
    const page = this.auditMessages();
    const target = this.historyIndex() + delta;
    if (this.historyLoading() || !page || target < 0 || target >= page.totalPages) return;
    this.loadHistory(target);
  }

  protected loadHistory(page = this.historyIndex()): void {
    const chatId = this.selectedChatId();
    if (chatId === null) return;
    this.historyRequest?.unsubscribe();
    this.historyIndex.set(page);
    this.auditMessages.set(null);
    this.historyError.set('');
    this.historyLoading.set(true);
    this.historyRequest = this.adminApi
      .auditHistory(chatId, page, 30)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (messages) => {
          this.auditMessages.set(messages);
          this.historyLoading.set(false);
        },
        error: () => {
          this.historyError.set('No pudimos cargar el historial de auditoría.');
          this.historyLoading.set(false);
        },
      });
  }

  protected invite(): void {
    const email = this.inviteEmail.trim();
    if (!email) return;
    this.inviteNotice.set('');
    this.adminApi.inviteAdmin(email).subscribe({
      next: () => {
        this.inviteNotice.set('Solicitud de invitación aceptada.');
        this.inviteEmail = '';
      },
      error: () => this.inviteNotice.set('No pudimos enviar la invitación.'),
    });
  }
}
