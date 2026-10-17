import { Component, OnInit, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { finalize } from 'rxjs';
import { AuthApiService } from '../../core/auth/auth-api.service';
import { apiMessage, authErrorMessage } from '../../core/auth/auth-error';
import { SessionService } from '../../core/auth/session.service';
import { PreferencesApiService } from '../../core/api/preferences-api.service';
import { UserApiService } from '../../core/api/user-api.service';
import {
  CompatibilityPercentage,
  Distance,
  Gender,
  MatchPreferences,
  MatchPreferencesRequest,
  SocialBattery,
  UserProfile,
  UserUpdateRequest,
} from '../../core/models/profile.models';
import { appEnvironment } from '../../core/config/app-environment';
import { BrandComponent } from '../../shared/brand/brand.component';

const DEFAULT_AVATAR = '/default-avatar.svg';

@Component({
  selector: 'app-onboarding',
  imports: [BrandComponent, ReactiveFormsModule],
  templateUrl: './onboarding.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './onboarding.component.scss',
})
export class OnboardingComponent implements OnInit {
  private readonly formBuilder = inject(FormBuilder);
  private readonly authApi = inject(AuthApiService);
  private readonly userApi = inject(UserApiService);
  private readonly preferencesApi = inject(PreferencesApiService);
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);

  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly linking = signal(false);
  protected readonly uploading = signal(false);
  protected readonly step = signal(1);
  protected readonly errorMessage = signal('');
  protected readonly profile = signal<UserProfile | null>(null);
  protected readonly preferences = signal<MatchPreferences | null>(null);
  protected readonly avatarChoice = signal<'default' | 'spotify' | 'url' | 'file'>('default');

  protected readonly profileForm = this.formBuilder.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(80)]],
    birthdate: ['', Validators.required],
    photo: [DEFAULT_AVATAR, Validators.required],
    gender: ['' as Gender | '', Validators.required],
    pronouns: ['', [Validators.required, Validators.maxLength(50)]],
    description: ['', [Validators.required, Validators.maxLength(500)]],
    socialBattery: ['AVAILABLE' as SocialBattery, Validators.required],
    currentSong: ['', Validators.maxLength(160)],
  });

  protected readonly preferencesForm = this.formBuilder.nonNullable.group({
    female: [false],
    male: [false],
    other: [false],
    minAge: [18, [Validators.required, Validators.min(18), Validators.max(100)]],
    maxAge: [45, [Validators.required, Validators.min(18), Validators.max(100)]],
    distance: ['CERCA' as Distance],
    compatibilityPercentage: ['NO_DESAFINAN' as CompatibilityPercentage],
    longTermRelationship: [true],
    justFriends: [false],
    rightNow: [false],
  });

  protected readonly maxBirthdate = this.yesterdayAsInputDate();

  ngOnInit(): void {
    const userId = this.session.userId();
    if (!userId) {
      void this.router.navigate(['/auth/login']);
      return;
    }
    this.load(userId);
  }

  protected linkSpotify(): void {
    this.linking.set(true);
    this.errorMessage.set('');
    this.authApi
      .linkSpotify()
      .pipe(finalize(() => this.linking.set(false)))
      .subscribe({
        next: ({ authorizationPath }) => {
          if (!authorizationPath.startsWith('/') || authorizationPath.startsWith('//')) {
            this.errorMessage.set('El servidor devolvió una ruta de Spotify no válida.');
            return;
          }
          window.location.assign(`${appEnvironment.apiBaseUrl}${authorizationPath}`);
        },
        error: (error: unknown) => this.errorMessage.set(authErrorMessage(error, 'link')),
      });
  }

  protected chooseAvatar(choice: 'default' | 'spotify' | 'url' | 'file'): void {
    this.avatarChoice.set(choice);
    if (choice === 'default') this.profileForm.controls.photo.setValue(DEFAULT_AVATAR);
    if (choice === 'spotify')
      this.profileForm.controls.photo.setValue(this.profile()?.photo ?? DEFAULT_AVATAR);
    if (choice === 'url') this.profileForm.controls.photo.setValue('');
  }

  protected uploadPhoto(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    const userId = this.session.userId();
    if (!file || !userId) return;
    this.uploading.set(true);
    this.errorMessage.set('');
    this.userApi
      .uploadPhoto(userId, file)
      .pipe(finalize(() => this.uploading.set(false)))
      .subscribe({
        next: (user) => {
          this.profile.set(user);
          this.profileForm.controls.photo.setValue(user.photo ?? DEFAULT_AVATAR);
          this.avatarChoice.set('file');
        },
        error: (error: unknown) =>
          this.errorMessage.set(this.apiError(error, 'No se pudo guardar la imagen.')),
      });
  }

  protected saveProfile(): void {
    if (this.profileForm.invalid) {
      this.profileForm.markAllAsTouched();
      return;
    }
    const userId = this.session.userId();
    if (!userId) return;
    const values = this.profileForm.getRawValue();
    const request: UserUpdateRequest = {
      ...values,
      userId,
      name: values.name.trim(),
      photo: values.photo.trim(),
      gender: values.gender as Gender,
      pronouns: values.pronouns.trim(),
      description: values.description.trim(),
      currentSong: values.currentSong.trim(),
    };
    this.saving.set(true);
    this.errorMessage.set('');
    this.userApi
      .update(userId, request)
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (user) => {
          this.profile.set(user);
          this.step.set(2);
        },
        error: (error: unknown) =>
          this.errorMessage.set(this.apiError(error, 'No se pudo guardar tu perfil.')),
      });
  }

  protected savePreferences(): void {
    if (!this.validPreferenceSelection()) {
      this.errorMessage.set('Selecciona al menos un género y una intención de conexión.');
      return;
    }
    if (
      this.preferencesForm.invalid ||
      this.preferencesForm.controls.minAge.value > this.preferencesForm.controls.maxAge.value
    ) {
      this.preferencesForm.markAllAsTouched();
      this.errorMessage.set('Revisa el rango de edad seleccionado.');
      return;
    }
    const userId = this.session.userId();
    if (!userId) return;
    const request = this.preferencesForm.getRawValue() as MatchPreferencesRequest;
    this.saving.set(true);
    this.errorMessage.set('');
    const operation = this.preferences()
      ? this.preferencesApi.update(userId, request)
      : this.preferencesApi.create(userId, request);
    operation.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: (preferences) => {
        this.preferences.set(preferences);
        void this.router.navigate(['/matches']);
      },
      error: (error: unknown) =>
        this.errorMessage.set(this.apiError(error, 'No se pudieron guardar tus preferencias.')),
    });
  }

  protected logout(): void {
    this.session.clear();
    void this.router.navigate(['/']);
  }

  protected imageUrl(photo: string | null): string {
    if (!photo) return DEFAULT_AVATAR;
    return photo.startsWith('/') ? `${appEnvironment.apiBaseUrl}${photo}` : photo;
  }

  private load(userId: number): void {
    this.userApi.getById(userId).subscribe({
      next: (user) => {
        this.profile.set(user);
        this.patchProfile(user);
        if (!user.spotifyLinked) {
          this.loading.set(false);
          return;
        }
        this.preferencesApi.getByUserId(userId).subscribe({
          next: (preferences) => {
            this.preferences.set(preferences);
            this.preferencesForm.patchValue({
              female: preferences.female,
              male: preferences.male,
              other: preferences.other,
              minAge: preferences.minAge,
              maxAge: preferences.maxAge,
              distance: preferences.distance ?? 'CERCA',
              compatibilityPercentage: preferences.compatibilityPercentage ?? 'NO_DESAFINAN',
              longTermRelationship: preferences.longTermRelationship,
              justFriends: preferences.justFriends,
              rightNow: preferences.rightNow,
            });
            this.loading.set(false);
          },
          error: (error: unknown) => {
            if (error instanceof HttpErrorResponse && error.status === 404) {
              this.loading.set(false);
              return;
            }
            this.errorMessage.set(this.apiError(error, 'No se pudieron cargar tus preferencias.'));
            this.loading.set(false);
          },
        });
      },
      error: (error: unknown) => {
        this.errorMessage.set(this.apiError(error, 'No se pudo cargar tu perfil.'));
        this.loading.set(false);
      },
    });
  }

  private patchProfile(user: UserProfile): void {
    this.profileForm.patchValue({
      name: user.name ?? '',
      birthdate: user.birthdate ?? '',
      photo: user.photo ?? DEFAULT_AVATAR,
      gender: user.gender ?? '',
      pronouns: user.pronouns ?? '',
      description: user.description ?? '',
      socialBattery: user.socialBattery ?? 'AVAILABLE',
      currentSong: user.currentSong ?? '',
    });
    this.avatarChoice.set(user.photo ? 'spotify' : 'default');
  }

  private validPreferenceSelection(): boolean {
    const values = this.preferencesForm.getRawValue();
    return (
      (values.female || values.male || values.other) &&
      (values.longTermRelationship || values.justFriends || values.rightNow)
    );
  }

  private apiError(error: unknown, fallback: string): string {
    if (error instanceof HttpErrorResponse && error.status === 0)
      return 'El servidor no está disponible.';
    if (error instanceof HttpErrorResponse && error.status === 401)
      return 'Tu sesión caducó. Vuelve a iniciar sesión.';
    return apiMessage(error) ?? fallback;
  }

  private yesterdayAsInputDate(): string {
    const date = new Date();
    date.setDate(date.getDate() - 1);
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
  }
}
