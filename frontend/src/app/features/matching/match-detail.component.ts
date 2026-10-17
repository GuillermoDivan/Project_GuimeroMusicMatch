import { Component, OnInit, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { MatchingApiService } from '../../core/api/matching-api.service';
import { SessionService } from '../../core/auth/session.service';
import { appEnvironment } from '../../core/config/app-environment';
import { MatchItem } from '../../core/models/matching.models';
import { UserProfile } from '../../core/models/profile.models';
import { BrandComponent } from '../../shared/brand/brand.component';

@Component({
  selector: 'app-match-detail',
  imports: [BrandComponent, RouterLink, DecimalPipe],
  templateUrl: './match-detail.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './match-detail.component.scss',
})
export class MatchDetailComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly matchingApi = inject(MatchingApiService);
  private readonly session = inject(SessionService);
  protected readonly match = signal<MatchItem | null>(null);
  protected readonly loading = signal(true);
  protected readonly errorMessage = signal('');
  protected readonly actionPending = signal(false);

  ngOnInit(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    if (!Number.isInteger(id) || id < 1) {
      this.errorMessage.set('El match solicitado no es válido.');
      this.loading.set(false);
      return;
    }
    this.matchingApi.getById(id).subscribe({
      next: (match) => {
        this.match.set(match);
        this.loading.set(false);
      },
      error: () => {
        this.errorMessage.set('No pudimos cargar este perfil.');
        this.loading.set(false);
      },
    });
  }

  protected person(): UserProfile | null {
    const match = this.match();
    return match
      ? match.user1.userId === this.session.userId()
        ? match.user2
        : match.user1
      : null;
  }
  protected imageUrl(photo: string | null): string {
    if (!photo) return '/default-avatar.svg';
    return photo.startsWith('/') ? `${appEnvironment.apiBaseUrl}${photo}` : photo;
  }
  protected compatibilityLabel(score: number): string {
    return score >= 91
      ? 'Melodías gemelas'
      : score >= 81
        ? 'Ritmo perfecto'
        : score >= 71
          ? 'Buenos acordes'
          : score >= 55
            ? 'Notas similares'
            : 'No desafinan';
  }
  protected closeMatch(): void {
    const id = this.match()?.matchId;
    if (!id || !window.confirm('¿Cerrar este match?')) return;
    this.actionPending.set(true);
    this.matchingApi.close(id).subscribe({
      next: () => history.back(),
      error: () => {
        this.errorMessage.set('No pudimos cerrar el match.');
        this.actionPending.set(false);
      },
    });
  }
  protected blockMatch(): void {
    const match = this.match();
    const userId = this.session.userId();
    if (
      !match ||
      !userId ||
      !window.confirm('¿Bloquear a esta persona? El match dejará de estar disponible.')
    )
      return;
    this.actionPending.set(true);
    this.matchingApi.block(userId, match.matchId).subscribe({
      next: () => history.back(),
      error: () => {
        this.errorMessage.set('No pudimos bloquear este perfil.');
        this.actionPending.set(false);
      },
    });
  }
}
