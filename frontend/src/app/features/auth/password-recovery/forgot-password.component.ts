import { Component, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthApiService } from '../../../core/auth/api/auth-api.service';
import { AuthShellComponent } from '../../../shared/auth-shell/auth-shell.component';

@Component({
  selector: 'app-forgot-password',
  imports: [ReactiveFormsModule, RouterLink, AuthShellComponent],
  changeDetection: ChangeDetectionStrategy.Eager,
  templateUrl: './forgot-password.component.html',
})
export class ForgotPasswordComponent {
  private readonly formBuilder = inject(FormBuilder);
  private readonly authApi = inject(AuthApiService);
  protected readonly pending = signal(false);
  protected readonly sent = signal(false);
  protected readonly errorMessage = signal('');
  protected readonly form = this.formBuilder.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.pending.set(true);
    this.errorMessage.set('');
    this.authApi
      .requestPasswordReset(this.form.controls.email.value)
      .pipe(finalize(() => this.pending.set(false)))
      .subscribe({
        next: () => this.sent.set(true),
        error: () =>
          this.errorMessage.set(
            'No pudimos procesar la solicitud. Inténtalo nuevamente más tarde.',
          ),
      });
  }
}
