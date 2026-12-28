import { Component, OnInit, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { SessionService } from '../../../core/auth/session/session.service';
import { BrandComponent } from '../../../shared/brand/brand.component';

const CALLBACK_ERRORS: Record<string, string> = {
  access_denied: 'Cancelaste la conexión con Spotify.',
  oauth_failed: 'Spotify no pudo completar la autenticación.',
  account_conflict: 'Esa cuenta de Spotify ya está vinculada a otro perfil.',
  spotify_authentication_failed: 'Spotify no pudo completar la autenticación.',
  spotify_link_required:
    'Ya existe una cuenta local con ese correo. Inicia sesión y vincula Spotify desde allí.',
  spotify_link_expired: 'La vinculación caducó. Iníciala nuevamente desde MusicMatch.',
  spotify_link_invalid: 'La solicitud de vinculación no es válida. Iníciala nuevamente.',
  spotify_already_linked: 'Esa cuenta de Spotify ya está vinculada a otro perfil.',
  local_account_already_linked: 'Tu cuenta local ya tiene otra cuenta de Spotify vinculada.',
  spotify_email_conflict: 'El correo de Spotify pertenece a otra cuenta de MusicMatch.',
  account_inactive: 'La cuenta de MusicMatch está desactivada.',
  spotify_profile_sync_failed: 'No pudimos sincronizar tu perfil musical. Inténtalo nuevamente.',
};

@Component({
  selector: 'app-callback',
  imports: [RouterLink, BrandComponent],
  templateUrl: './callback.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './callback.component.scss',
})
export class CallbackComponent implements OnInit {
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);

  protected readonly processing = signal(true);
  protected readonly errorMessage = signal('');

  ngOnInit(): void {
    const fragment = window.location.hash.slice(1);
    window.history.replaceState(null, '', `${window.location.pathname}${window.location.search}`);

    const params = new URLSearchParams(fragment);
    const error = params.get('error');
    if (error) {
      this.showError(Object.hasOwn(CALLBACK_ERRORS, error)
        ? CALLBACK_ERRORS[error]
        : 'No se pudo conectar Spotify. Inténtalo de nuevo.');
      return;
    }

    const token = params.get('token');
    const refreshToken = params.get('refresh');
    const userId = Number(params.get('userId'));
    if (!token || !refreshToken || !Number.isInteger(userId) || userId <= 0) {
      this.showError('La respuesta de autenticación está incompleta. Vuelve a intentarlo.');
      return;
    }

    this.session.setSession({
      token,
      refreshToken,
      userId,
      role: params.get('role') === 'ADMIN' ? 'ADMIN' : 'USER',
    });
    void this.router.navigate([params.get('role') === 'ADMIN' ? '/admin/reports' : '/onboarding']);
  }

  private showError(message: string): void {
    this.processing.set(false);
    this.errorMessage.set(message);
  }
}
