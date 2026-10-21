import { Component, DestroyRef, OnInit, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Subscription, takeUntil } from 'rxjs';
import { MatchingApiService } from '../../core/api/matching-api.service';
import { SessionService } from '../../core/auth/session.service';
import { profileImageUrl } from '../../core/models/profile-image';
import { apiMessage } from '../../core/auth/auth-error';
import { MatchItem, PageResponse } from '../../core/models/matching.models';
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
  private readonly destroyRef = inject(DestroyRef);
  private request = new Subscription();
  private version = 0;

  protected readonly matches = signal<MatchItem[]>([]);
  protected readonly loading = signal(true);
  protected readonly generating = signal(false);
  protected readonly errorMessage = signal('');
  protected readonly notice = signal('');
  protected readonly generationError = signal('');
  protected readonly geographyRequired = signal(false);
  protected readonly page = signal<PageResponse<MatchItem> | null>(null);
  protected readonly requestedIndex = signal(0);

  ngOnInit(): void {
    this.refresh(true);
  }

  protected refresh(generate = false): void {
    const userId = this.session.userId();
    if (!userId) return;
    this.request.unsubscribe();
    this.request = new Subscription();
    const version = ++this.version;
    this.errorMessage.set('');
    this.notice.set('');
    this.generationError.set('');
    this.geographyRequired.set(false);
    this.generating.set(generate);
    if (generate) {
      this.request.add(this.matchingApi
        .generate(userId)
        .pipe(takeUntilDestroyed(this.destroyRef), takeUntil(this.session.invalidated))
        .subscribe({
          next: () => {
            if (version !== this.version) return;
            this.generating.set(false);
            this.loadList(userId, 0, version);
          },
          error: error => {
            if (version !== this.version) return;
            this.generating.set(false);
            this.geographyRequired.set(['LOCATION_REQUIRED', 'DISTANCE_REQUIRED'].includes(error?.error?.code));
            this.generationError.set(apiMessage(error) ?? 'No pudimos generar matches. Puedes reintentar.');
            this.loadList(userId, this.page()?.number ?? 0, version);
          },
        }));
      return;
    }
    this.loadList(userId, this.requestedIndex(), version);
  }

  protected move(delta: number): void {
    const page = this.page();
    if (!page || this.loading() || this.generating()) return;
    const target = page.number + delta;
    if (target < 0 || target >= page.totalPages) return;
    this.requestedIndex.set(target);
    this.refresh();
  }

  protected other(match: MatchItem): UserProfile {
    return match.user1.userId === this.session.userId() ? match.user2 : match.user1;
  }

  protected imageUrl(photo: string | null): string {
    return profileImageUrl(photo);
  }

  protected compatibilityLabel(score: number): string {
    if (score >= 91) return 'Melodías gemelas';
    if (score >= 81) return 'Ritmo perfecto';
    if (score >= 71) return 'Buenos acordes';
    if (score >= 55) return 'Notas similares';
    return 'No desafinan';
  }

  private loadList(userId: number, index: number, version: number): void {
    this.requestedIndex.set(index);
    if (this.page()?.number !== index) {
      this.page.set(null);
      this.matches.set([]);
    }
    this.loading.set(true);
    this.request.add(this.matchingApi
      .list(userId, index, 20)
      .pipe(takeUntilDestroyed(this.destroyRef), takeUntil(this.session.invalidated))
      .subscribe({
        next: (page) => {
          if (version !== this.version) return;
          this.page.set(page);
          this.matches.set(page.content ?? []);
          this.loading.set(false);
        },
        error: () => {
          if (version !== this.version) return;
          this.loading.set(false);
          this.errorMessage.set('No pudimos cargar tus matches. Inténtalo nuevamente.');
        },
      }));
  }
}
