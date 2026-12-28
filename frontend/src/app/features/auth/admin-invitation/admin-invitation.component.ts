import { Component, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthApiService } from '../../../core/auth/api/auth-api.service';
import { AuthShellComponent } from '../../../shared/auth-shell/auth-shell.component';

@Component({
  selector: 'app-admin-invitation',
  imports: [ReactiveFormsModule, RouterLink, AuthShellComponent],
  changeDetection: ChangeDetectionStrategy.Eager,
  templateUrl: './admin-invitation.component.html',
})
export class AdminInvitationComponent {
  private readonly formBuilder = inject(FormBuilder);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly authApi = inject(AuthApiService);
  protected readonly pending = signal(false);
  protected readonly errorMessage = signal('');
  protected readonly form = this.formBuilder.nonNullable.group({
    name: ['', Validators.required],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    confirmation: ['', Validators.required],
  });

  protected submit(): void {
    if (
      this.form.invalid ||
      this.form.controls.password.value !== this.form.controls.confirmation.value
    ) {
      this.form.markAllAsTouched();
      this.errorMessage.set('Completa los campos y confirma una contraseña de 8 a 72 caracteres.');
      return;
    }
    const token = this.route.snapshot.queryParamMap.get('token');
    if (!token) {
      this.errorMessage.set('La invitación está incompleta.');
      return;
    }
    this.pending.set(true);
    this.errorMessage.set('');
    this.authApi
      .acceptAdminInvitation(
        token,
        this.form.controls.name.value,
        this.form.controls.password.value,
      )
      .pipe(finalize(() => this.pending.set(false)))
      .subscribe({
        next: () =>
          void this.router.navigate(['/auth/login'], { queryParams: { adminCreated: true } }),
        error: (error: unknown) => this.errorMessage.set(
          error instanceof HttpErrorResponse && error.status === 400
            ? 'No pudimos aceptar la invitación. Revisa los datos y el enlace.'
            : 'No pudimos aceptar la invitación en este momento. Inténtalo de nuevo más tarde.',
        ),
      });
  }
}
