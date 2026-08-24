import { Component, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize, switchMap, throwError } from 'rxjs';
import { AuthApiService } from '../../../core/auth/auth-api.service';
import { authErrorMessage } from '../../../core/auth/auth-error';
import { SessionService } from '../../../core/auth/session.service';
import { Gender, RegisterRequest } from '../../../core/models/auth.models';
import { AuthShellComponent } from '../../../shared/auth-shell/auth-shell.component';

const DEFAULT_AVATAR = '/default-avatar.svg';

function pastDate(control: AbstractControl<string>): ValidationErrors | null {
  if (!control.value) return null;
  const selected = new Date(`${control.value}T00:00:00`);
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  return selected < today ? null : { pastDate: true };
}

function yesterdayAsInputDate(): string {
  const yesterday = new Date();
  yesterday.setDate(yesterday.getDate() - 1);
  const year = yesterday.getFullYear();
  const month = String(yesterday.getMonth() + 1).padStart(2, '0');
  const day = String(yesterday.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

@Component({
  selector: 'app-register',
  imports: [ReactiveFormsModule, RouterLink, AuthShellComponent],
  templateUrl: './register.component.html',
  styleUrl: './register.component.scss',
})
export class RegisterComponent {
  private readonly formBuilder = inject(FormBuilder);
  private readonly authApi = inject(AuthApiService);
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);

  protected readonly pending = signal(false);
  protected readonly errorMessage = signal('');
  protected readonly maxBirthdate = yesterdayAsInputDate();
  protected readonly form = this.formBuilder.nonNullable.group({
    name: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(80)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    birthdate: ['', [Validators.required, pastDate]],
    photo: [DEFAULT_AVATAR, [Validators.required, Validators.pattern(/\S/)]],
    gender: ['' as Gender | '', Validators.required],
    pronouns: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(50)]],
    description: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(500)]],
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const values = this.form.getRawValue();
    const request: RegisterRequest = {
      ...values,
      name: values.name.trim(),
      email: values.email.trim(),
      photo: values.photo.trim(),
      pronouns: values.pronouns.trim(),
      description: values.description.trim(),
    } as RegisterRequest;
    this.pending.set(true);
    this.errorMessage.set('');
    this.authApi.register(request).pipe(
      switchMap((response) => response.userId
        ? this.authApi.login({ email: request.email, password: request.password })
        : throwError(() => new Error('Respuesta de registro incompleta'))),
      finalize(() => this.pending.set(false)),
    ).subscribe({
      next: (authSession) => {
        this.session.setSession(authSession);
        void this.router.navigate(['/onboarding']);
      },
      error: (error: unknown) => this.errorMessage.set(authErrorMessage(error, 'register')),
    });
  }
}
