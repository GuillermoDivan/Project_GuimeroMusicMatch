import { Component, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthApiService } from '../../../core/auth/api/auth-api.service';
import { authErrorMessage } from '../../../core/auth/errors/auth-error';
import { SessionService } from '../../../core/auth/session/session.service';
import { appEnvironment } from '../../../core/config/app-environment';
import { AuthShellComponent } from '../../../shared/auth-shell/auth-shell.component';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule, RouterLink, AuthShellComponent],
  changeDetection: ChangeDetectionStrategy.Eager,
  templateUrl: './login.component.html',
})
export class LoginComponent {
  private readonly formBuilder = inject(FormBuilder);
  private readonly authApi = inject(AuthApiService);
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly pending = signal(false);
  protected readonly errorMessage = signal('');
  protected readonly notice = signal('');
  protected readonly form = this.formBuilder.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });

  constructor() {
    if (this.route.snapshot.queryParamMap.get('registered') === 'true') {
      this.notice.set(
        'Cuenta creada. Ahora inicia sesión para continuar con la vinculación de Spotify.',
      );
    }
    if (this.route.snapshot.queryParamMap.get('reactivated') === 'true') {
      this.notice.set('Cuenta reactivada. Inicia sesión para continuar.');
    }
    if (this.route.snapshot.queryParamMap.get('passwordReset') === 'true') {
      this.notice.set('Contraseña actualizada. Inicia sesión para continuar.');
    }
    if (this.route.snapshot.queryParamMap.get('adminCreated') === 'true') {
      this.notice.set('Cuenta administrativa creada. Inicia sesión para continuar.');
    }
  }

  protected loginWithSpotify(): void {
    window.location.assign(appEnvironment.spotifyAuthorizationUrl);
  }

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.pending.set(true);
    this.errorMessage.set('');
    this.authApi
      .login(this.form.getRawValue())
      .pipe(finalize(() => this.pending.set(false)))
      .subscribe({
        next: (authSession) => {
          this.session.setSession(authSession);
          void this.router.navigate([
            authSession.role === 'ADMIN' ? '/admin/reports' : '/onboarding',
          ]);
        },
        error: (error: unknown) => this.errorMessage.set(authErrorMessage(error, 'login')),
      });
  }
}
