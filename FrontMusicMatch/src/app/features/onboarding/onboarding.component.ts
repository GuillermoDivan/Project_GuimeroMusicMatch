import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthApiService } from '../../core/auth/auth-api.service';
import { authErrorMessage } from '../../core/auth/auth-error';
import { SessionService } from '../../core/auth/session.service';
import { appEnvironment } from '../../core/config/app-environment';
import { BrandComponent } from '../../shared/brand/brand.component';

@Component({
  selector: 'app-onboarding',
  imports: [BrandComponent],
  templateUrl: './onboarding.component.html',
  styleUrl: './onboarding.component.scss',
})
export class OnboardingComponent {
  private readonly authApi = inject(AuthApiService);
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);

  protected readonly linking = signal(false);
  protected readonly errorMessage = signal('');

  protected linkSpotify(): void {
    this.linking.set(true);
    this.errorMessage.set('');
    this.authApi.linkSpotify().pipe(
      finalize(() => this.linking.set(false)),
    ).subscribe({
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

  protected logout(): void {
    this.session.clear();
    void this.router.navigate(['/auth/login']);
  }
}
