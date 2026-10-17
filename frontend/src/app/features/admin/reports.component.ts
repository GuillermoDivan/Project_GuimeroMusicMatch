import { Component, OnInit, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AdminApiService } from '../../core/api/admin-api.service';
import { MessagePage, ModerationStatus, ReportedMessage } from '../../core/models/matching.models';
import { BrandComponent } from '../../shared/brand/brand.component';

@Component({
  selector: 'app-admin-reports',
  imports: [BrandComponent, DatePipe, FormsModule],
  templateUrl: './reports.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './reports.component.scss',
})
export class AdminReportsComponent implements OnInit {
  private readonly adminApi = inject(AdminApiService);
  protected readonly reports = signal<ReportedMessage[]>([]);
  protected readonly auditMessages = signal<MessagePage | null>(null);
  protected readonly loading = signal(true);
  protected readonly errorMessage = signal('');
  protected readonly statuses: ModerationStatus[] = [
    'PENDING',
    'IN_REVIEW',
    'DISMISSED',
    'ACTIONED',
  ];
  protected inviteEmail = '';
  protected readonly inviteNotice = signal('');

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.adminApi.listReports().subscribe({
      next: (page) => {
        this.reports.set(page.content ?? []);
        this.loading.set(false);
      },
      error: () => {
        this.errorMessage.set('No tienes acceso o no pudimos cargar los reportes.');
        this.loading.set(false);
      },
    });
  }

  protected update(report: ReportedMessage, event: Event): void {
    const status = (event.target as HTMLSelectElement).value as ModerationStatus;
    this.adminApi
      .updateStatus(report.reportedMessageId, status)
      .subscribe({
        next: (updated) =>
          this.reports.update((items) =>
            items.map((item) =>
              item.reportedMessageId === updated.reportedMessageId ? updated : item,
            ),
          ),
        error: () => this.errorMessage.set('No pudimos actualizar el reporte.'),
      });
  }

  protected history(report: ReportedMessage): void {
    this.adminApi
      .auditHistory(report.chat.chatId)
      .subscribe({
        next: (messages) => this.auditMessages.set(messages),
        error: () => this.errorMessage.set('No pudimos cargar el historial de auditoría.'),
      });
  }

  protected invite(): void {
    const email = this.inviteEmail.trim();
    if (!email) return;
    this.adminApi.inviteAdmin(email).subscribe({
      next: () => {
        this.inviteNotice.set('Invitación enviada.');
        this.inviteEmail = '';
      },
      error: () => this.inviteNotice.set('No pudimos enviar la invitación.'),
    });
  }
}
