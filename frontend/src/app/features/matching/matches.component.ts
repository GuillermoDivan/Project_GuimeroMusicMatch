import { Component, OnInit, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { MatchingApiService } from '../../core/api/matching-api.service';
import { SessionService } from '../../core/auth/session.service';
import { appEnvironment } from '../../core/config/app-environment';
import { MatchItem } from '../../core/models/matching.models';
import { UserProfile } from '../../core/models/profile.models';
import { BrandComponent } from '../../shared/brand/brand.component';

@Component({
  selector: 'app-matches',
  imports: [BrandComponent, RouterLink, DecimalPipe],
  templateUrl: './matches.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './matches.component.scss',
})
export class MatchesComponent implements OnInit {
  private readonly matchingApi = inject(MatchingApiService);
  private readonly session = inject(SessionService);

  protected readonly matches = signal<MatchItem[]>([]);
  protected readonly loading = signal(true);
  protected readonly generating = signal(false);
  protected readonly errorMessage = signal('');
  protected readonly notice = signal('');

  ngOnInit(): void {
    this.refresh(true);
  }

  protected refresh(generate = false): void {
    const userId = this.session.userId();
    if (!userId) return;
    this.errorMessage.set('');
    if (generate) {
      this.generating.set(true);
      this.matchingApi
        .generate(userId)
        .pipe(finalize(() => this.generating.set(false)))
        .subscribe({
          next: () => this.loadList(userId),
          error: () => {
            this.notice.set('No hubo nuevos matches para agregar. Mostramos los que ya tienes.');
            this.loadList(userId);
          },
        });
      return;
    }
    this.loadList(userId);
  }

  protected other(match: MatchItem): UserProfile {
    return match.user1.userId === this.session.userId() ? match.user2 : match.user1;
  }

  protected imageUrl(photo: string | null): string {
    if (!photo) return '/default-avatar.svg';
    return photo.startsWith('/') ? `${appEnvironment.apiBaseUrl}${photo}` : photo;
  }

  protected compatibilityLabel(score: number): string {
    if (score >= 91) return 'Melodías gemelas';
    if (score >= 81) return 'Ritmo perfecto';
    if (score >= 71) return 'Buenos acordes';
    if (score >= 55) return 'Notas similares';
    return 'No desafinan';
  }

  private loadList(userId: number): void {
    this.loading.set(true);
    this.matchingApi
      .list(userId)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (page) => this.matches.set(page.content ?? []),
        error: () => this.errorMessage.set('No pudimos cargar tus matches. Inténtalo nuevamente.'),
      });
  }
}
