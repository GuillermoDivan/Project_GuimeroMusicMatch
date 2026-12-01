import { Component, DestroyRef, OnInit, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MatchingApiService } from '../../../core/api/matching/matching-api.service';
import { SessionService } from '../../../core/auth/session/session.service';
import { withinView } from '../../../core/auth/utils/within-view';
import { profileImageUrl } from '../../../core/models/profile-image';
import { MatchItem } from '../../../core/models/match-item';
import { UserProfile } from '../../../core/models/user-profile';
import { BrandComponent } from '../../../shared/brand/brand.component';
import { compatibilityLabel } from '../shared/compatibility-label';

@Component({
  selector: 'app-match-detail',
  imports: [BrandComponent, RouterLink, DecimalPipe],
  templateUrl: './match-detail.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './match-detail.component.scss',
})
export class MatchDetailComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly matchingApi = inject(MatchingApiService);
  private readonly session = inject(SessionService);
  private readonly withinView = withinView(this.session, inject(DestroyRef));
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
    this.matchingApi.getById(id).pipe(this.withinView()).subscribe({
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
  protected readonly imageUrl = profileImageUrl;
  protected readonly compatibilityLabel = compatibilityLabel;
  protected closeMatch(): void {
    const id = this.match()?.matchId;
    if (!id || !window.confirm('¿Cerrar este match?')) return;
    this.actionPending.set(true);
    this.errorMessage.set('');
    this.matchingApi.close(id).pipe(this.withinView()).subscribe({
      next: () => void this.router.navigate(['/matches']),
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
    this.errorMessage.set('');
    this.matchingApi.block(userId, match.matchId).pipe(this.withinView()).subscribe({
      next: () => void this.router.navigate(['/matches']),
      error: () => {
        this.errorMessage.set('No pudimos bloquear este perfil.');
        this.actionPending.set(false);
      },
    });
  }

}
