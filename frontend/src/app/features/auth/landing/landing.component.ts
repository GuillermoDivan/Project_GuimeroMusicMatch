import { Component, ChangeDetectionStrategy } from '@angular/core';
import { RouterLink } from '@angular/router';
import { appEnvironment } from '../../../core/config/app-environment';
import { AuthShellComponent } from '../../../shared/auth-shell/auth-shell.component';

@Component({
  selector: 'app-landing',
  imports: [RouterLink, AuthShellComponent],
  templateUrl: './landing.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './landing.component.scss',
})
export class LandingComponent {
  protected loginWithSpotify(): void {
    window.location.assign(appEnvironment.spotifyAuthorizationUrl);
  }
}
