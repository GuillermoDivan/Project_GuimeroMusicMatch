import { Component, DestroyRef, OnInit, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EMPTY, MonoTypeOperatorFunction, defer, takeUntil } from 'rxjs';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthApiService } from '../../core/auth/auth-api.service';
import { SessionService } from '../../core/auth/session.service';
import { SessionLifecycleService } from '../../core/auth/session-lifecycle.service';
import { PreferencesApiService } from '../../core/api/preferences-api.service';
import { UserApiService } from '../../core/api/user-api.service';
import { appEnvironment } from '../../core/config/app-environment';
import {
  MatchPreferences,
  MatchPreferencesRequest,
  UserProfile,
  UserUpdateRequest,
} from '../../core/models/profile.models';
import { BrandComponent } from '../../shared/brand/brand.component';
import { profileImageUrl } from '../../core/models/profile-image';
import { LocationControlComponent } from '../../shared/location/location-control.component';

@Component({
  selector: 'app-profile',
  imports: [BrandComponent, RouterLink, ReactiveFormsModule, LocationControlComponent],
  templateUrl: './profile.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './profile.component.scss',
})
export class ProfileComponent implements OnInit {
  private readonly userApi = inject(UserApiService);
  private readonly preferencesApi = inject(PreferencesApiService);
  private readonly authApi = inject(AuthApiService);
  private readonly session = inject(SessionService);
  private readonly viewGeneration = this.session.generation();
  private readonly destroyRef = inject(DestroyRef);
  private readonly lifecycle = inject(SessionLifecycleService);
  private readonly router = inject(Router);
  protected readonly profile = signal<UserProfile | null>(null);
  protected readonly preferences = signal<MatchPreferences | null>(null);
  protected readonly blocked = signal<UserProfile[]>([]);
  protected readonly preferencesState = signal<'loading' | 'exists' | 'absent' | 'error'>('loading');
  protected readonly blockedState = signal<'loading' | 'exists' | 'error'>('loading');
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly errorMessage = signal('');
  protected readonly notice = signal('');
  private readonly formBuilder = inject(FormBuilder);
  protected readonly profileForm = this.formBuilder.nonNullable.group({
    name: ['', Validators.required],
    birthdate: ['', Validators.required],
    photo: ['', Validators.required],
    gender: ['MASCULINO', Validators.required],
    pronouns: ['', Validators.required],
    description: ['', Validators.required],
    socialBattery: ['AVAILABLE', Validators.required],
    currentSong: [''],
  });
  protected readonly preferencesForm = this.formBuilder.nonNullable.group({
    female: [false],
    male: [false],
    other: [false],
    minAge: [18, [Validators.required, Validators.min(18), Validators.max(100)]],
    maxAge: [45, [Validators.required, Validators.min(18), Validators.max(100)]],
    distance: ['', Validators.required],
    compatibilityPercentage: ['NO_DESAFINAN'],
    longTermRelationship: [true],
    justFriends: [false],
    rightNow: [false],
  });

  ngOnInit(): void {
    const userId = this.session.userId();
    if (!userId) {
      void this.router.navigate(['/auth/login']);
      return;
    }
    this.userApi.getById(userId).pipe(this.withinView()).subscribe({
      next: (profile) => {
        this.profile.set(profile);
        this.profileForm.patchValue({
          name: profile.name ?? '',
          birthdate: profile.birthdate ?? '',
          photo: profile.photo ?? '',
          gender: profile.gender ?? 'MASCULINO',
          pronouns: profile.pronouns ?? '',
          description: profile.description ?? '',
          socialBattery: profile.socialBattery ?? 'AVAILABLE',
          currentSong: profile.currentSong ?? '',
        });
        this.loading.set(false);
      },
      error: () => {
        this.errorMessage.set('No pudimos cargar tu perfil.');
        this.loading.set(false);
      },
    });
    this.loadPreferences();
    this.loadBlocked();
  }

  protected loadPreferences(): void {
    const userId = this.session.userId();
    if (!userId) return;
    this.preferencesState.set('loading');
    this.preferencesApi.getByUserId(userId).pipe(this.withinView()).subscribe({
      next: (preferences) => {
        this.preferences.set(preferences);
        this.preferencesState.set('exists');
        this.preferencesForm.patchValue({
          ...preferences,
          distance: preferences.distance ?? '',
          compatibilityPercentage: preferences.compatibilityPercentage ?? 'NO_DESAFINAN',
        });
      },
      error: error => this.preferencesState.set(error.status === 404 ? 'absent' : 'error'),
    });
  }

  protected saveProfile(): void {
    const userId = this.session.userId();
    if (!userId || this.profileForm.invalid) return;
    this.saving.set(true);
    this.notice.set('');
    this.errorMessage.set('');
    const request = { ...this.profileForm.getRawValue(), userId } as UserUpdateRequest;
    this.userApi.update(userId, request).pipe(this.withinView()).subscribe({
      next: (profile) => {
        this.profile.set(profile);
        this.notice.set('Perfil guardado.');
        this.saving.set(false);
      },
      error: () => {
        this.errorMessage.set('No pudimos guardar tu perfil.');
        this.saving.set(false);
      },
    });
  }

  protected savePreferences(): void {
    const userId = this.session.userId();
    this.notice.set('');
    if (!['exists', 'absent'].includes(this.preferencesState())) {
      this.errorMessage.set('Carga tus preferencias antes de guardar.');
      return;
    }
    if (!userId || this.preferencesForm.invalid || this.preferencesForm.value.minAge! > this.preferencesForm.value.maxAge!) {
      this.errorMessage.set('Revisa el rango de edad.');
      return;
    }
    this.saving.set(true);
    this.errorMessage.set('');
    const request = this.preferencesForm.getRawValue() as MatchPreferencesRequest;
    const operation = this.preferences()
      ? this.preferencesApi.update(userId, request)
      : this.preferencesApi.create(userId, request);
    operation.pipe(this.withinView()).subscribe({
      next: (preferences) => {
        this.preferences.set(preferences);
        this.preferencesState.set('exists');
        this.notice.set('Preferencias guardadas.');
        this.saving.set(false);
      },
      error: () => {
        this.errorMessage.set('No pudimos guardar tus preferencias.');
        this.saving.set(false);
      },
    });
  }

  protected uploadPhoto(event: Event): void {
    const file = (event.target as HTMLInputElement).files?.[0];
    const userId = this.session.userId();
    if (!file || !userId) return;
    this.notice.set('');
    this.errorMessage.set('');
    this.userApi.uploadPhoto(userId, file).pipe(this.withinView()).subscribe({
      next: (profile) => {
        this.profile.set(profile);
        this.profileForm.controls.photo.setValue(profile.photo ?? '');
        this.notice.set('Imagen actualizada.');
      },
      error: () => this.errorMessage.set('No pudimos guardar la imagen.'),
    });
  }

  protected linkSpotify(): void {
    this.authApi
      .linkSpotify()
      .pipe(this.withinView())
      .subscribe({
        next: ({ authorizationPath }) =>
          window.location.assign(`${appEnvironment.apiBaseUrl}${authorizationPath}`),
        error: () => this.errorMessage.set('No pudimos iniciar la vinculación con Spotify.'),
      });
  }

  protected unban(user: UserProfile): void {
    const userId = this.session.userId();
    if (!userId || !window.confirm(`¿Desbloquear a ${user.name ?? 'esta persona'}?`)) return;
    this.userApi.unban(userId, user.userId).pipe(this.withinView()).subscribe({
      next: () => {
        this.blocked.update((users) => users.filter((blocked) => blocked.userId !== user.userId));
        this.notice.set('Persona desbloqueada.');
      },
      error: () => this.errorMessage.set('No pudimos desbloquear a esta persona.'),
    });
  }

  protected deactivate(): void {
    const userId = this.session.userId();
    if (
      !userId ||
      !window.confirm('Te enviaremos un correo para reactivar la cuenta. ¿Desactivarla ahora?')
    )
      return;
    this.userApi.toggleActive(userId).pipe(this.withinView()).subscribe({
      next: () => {
        this.session.clear();
        void this.router.navigate(['/auth/login']);
      },
      error: () => this.errorMessage.set('No pudimos desactivar tu cuenta.'),
    });
  }

  protected logout(): void {
    this.lifecycle.logout();
  }

  protected imageUrl(photo: string | null): string {
    return profileImageUrl(photo);
  }

  protected loadBlocked(): void {
    const userId = this.session.userId();
    if (!userId) return;
    this.blockedState.set('loading');
    this.userApi
      .getBanned(userId)
      .pipe(this.withinView())
      .subscribe({ next: (users) => { this.blocked.set(users); this.blockedState.set('exists'); }, error: () => this.blockedState.set('error') });
  }

  private withinView<T>(): MonoTypeOperatorFunction<T> {
    return source => defer(() => this.destroyRef.destroyed || this.viewGeneration !== this.session.generation()
      ? EMPTY
      : source.pipe(takeUntil(this.session.invalidated), takeUntilDestroyed(this.destroyRef)));
  }
}
