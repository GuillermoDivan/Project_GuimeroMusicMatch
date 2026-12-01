import { Component, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthApiService } from '../../../core/auth/api/auth-api.service';
import { AuthShellComponent } from '../../../shared/auth-shell/auth-shell.component';

@Component({
  selector: 'app-reset-password',
  imports: [ReactiveFormsModule, RouterLink, AuthShellComponent],
  changeDetection: ChangeDetectionStrategy.Eager,
  templateUrl: './reset-password.component.html',
})
export class ResetPasswordComponent {
  private readonly formBuilder = inject(FormBuilder);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly authApi = inject(AuthApiService);
  protected readonly pending = signal(false);
  protected readonly errorMessage = signal('');
  protected readonly form = this.formBuilder.nonNullable.group({
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    confirmation: ['', Validators.required],
  });

  protected submit(): void {
    if (
      this.form.invalid ||
      this.form.controls.password.value !== this.form.controls.confirmation.value
    ) {
      this.form.markAllAsTouched();
      this.errorMessage.set('Las contraseñas deben coincidir y tener entre 8 y 72 caracteres.');
      return;
    }
    const token = this.route.snapshot.queryParamMap.get('token');
    if (!token) {
      this.errorMessage.set('El enlace de recuperación está incompleto.');
      return;
    }
    this.pending.set(true);
    this.errorMessage.set('');
    this.authApi
      .resetPassword(token, this.form.controls.password.value)
      .pipe(finalize(() => this.pending.set(false)))
      .subscribe({
        next: () =>
          void this.router.navigate(['/auth/login'], { queryParams: { passwordReset: true } }),
        error: (error: unknown) => this.errorMessage.set(
          error instanceof HttpErrorResponse && error.status === 400
            ? 'No pudimos cambiar la contraseña. Revisa los datos y el enlace.'
            : 'No pudimos cambiar la contraseña en este momento. Inténtalo de nuevo más tarde.',
        ),
      });
  }
}
