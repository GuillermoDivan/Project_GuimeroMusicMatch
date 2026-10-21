import { Component, DestroyRef, OnInit, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EMPTY, MonoTypeOperatorFunction, defer, takeUntil } from 'rxjs';
import { DecimalPipe } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MatchingApiService } from '../../core/api/matching-api.service';
import { SessionService } from '../../core/auth/session.service';
import { profileImageUrl } from '../../core/models/profile-image';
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
  private readonly router = inject(Router);
  private readonly matchingApi = inject(MatchingApiService);
  private readonly session = inject(SessionService);
  private readonly viewGeneration = this.session.generation();
  private readonly destroyRef = inject(DestroyRef);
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
  protected imageUrl(photo: string | null): string {
    return profileImageUrl(photo);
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

  private withinView<T>(): MonoTypeOperatorFunction<T> {
    return source => defer(() => this.destroyRef.destroyed || this.viewGeneration !== this.session.generation()
      ? EMPTY
      : source.pipe(takeUntil(this.session.invalidated), takeUntilDestroyed(this.destroyRef)));
  }
}
