import { Component, OnInit, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthApiService } from '../../core/auth/auth-api.service';
import { SessionService } from '../../core/auth/session.service';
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

@Component({
  selector: 'app-profile',
  imports: [BrandComponent, RouterLink, ReactiveFormsModule],
  templateUrl: './profile.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './profile.component.scss',
})
export class ProfileComponent implements OnInit {
  private readonly userApi = inject(UserApiService);
  private readonly preferencesApi = inject(PreferencesApiService);
  private readonly authApi = inject(AuthApiService);
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);
  protected readonly profile = signal<UserProfile | null>(null);
  protected readonly preferences = signal<MatchPreferences | null>(null);
  protected readonly blocked = signal<UserProfile[]>([]);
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
    minAge: [18],
    maxAge: [45],
    distance: ['CERCA'],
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
    this.userApi.getById(userId).subscribe({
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
    this.preferencesApi.getByUserId(userId).subscribe({
      next: (preferences) => {
        this.preferences.set(preferences);
        this.preferencesForm.patchValue({
          ...preferences,
          distance: preferences.distance ?? 'CERCA',
          compatibilityPercentage: preferences.compatibilityPercentage ?? 'NO_DESAFINAN',
        });
      },
      error: () => undefined,
    });
    this.loadBlocked(userId);
  }

  protected saveProfile(): void {
    const userId = this.session.userId();
    if (!userId || this.profileForm.invalid) return;
    this.saving.set(true);
    this.notice.set('');
    this.errorMessage.set('');
    const request = { ...this.profileForm.getRawValue(), userId } as UserUpdateRequest;
    this.userApi.update(userId, request).subscribe({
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
    if (!userId || this.preferencesForm.value.minAge! > this.preferencesForm.value.maxAge!) {
      this.errorMessage.set('Revisa el rango de edad.');
      return;
    }
    this.saving.set(true);
    this.errorMessage.set('');
    const request = this.preferencesForm.getRawValue() as MatchPreferencesRequest;
    const operation = this.preferences()
      ? this.preferencesApi.update(userId, request)
      : this.preferencesApi.create(userId, request);
    operation.subscribe({
      next: (preferences) => {
        this.preferences.set(preferences);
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
    this.userApi.uploadPhoto(userId, file).subscribe({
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
      .subscribe({
        next: ({ authorizationPath }) =>
          window.location.assign(`${appEnvironment.apiBaseUrl}${authorizationPath}`),
        error: () => this.errorMessage.set('No pudimos iniciar la vinculación con Spotify.'),
      });
  }

  protected unban(user: UserProfile): void {
    const userId = this.session.userId();
    if (!userId || !window.confirm(`¿Desbloquear a ${user.name ?? 'esta persona'}?`)) return;
    this.userApi.unban(userId, user.userId).subscribe({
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
    this.userApi.toggleActive(userId).subscribe({
      next: () => {
        this.session.clear();
        void this.router.navigate(['/auth/login']);
      },
      error: () => this.errorMessage.set('No pudimos desactivar tu cuenta.'),
    });
  }

  protected logout(): void {
    const refreshToken = this.session.refreshToken();
    if (!refreshToken) {
      this.session.clear();
      void this.router.navigate(['/auth/login']);
      return;
    }
    this.authApi.logout(refreshToken).subscribe({
      next: () => {
        this.session.clear();
        void this.router.navigate(['/auth/login']);
      },
      error: () => {
        this.session.clear();
        void this.router.navigate(['/auth/login']);
      },
    });
  }

  protected imageUrl(photo: string | null): string {
    return photo?.startsWith('/')
      ? `${appEnvironment.apiBaseUrl}${photo}`
      : photo || '/default-avatar.svg';
  }

  private loadBlocked(userId: number): void {
    this.userApi
      .getBanned(userId)
      .subscribe({ next: (users) => this.blocked.set(users), error: () => undefined });
  }
}
