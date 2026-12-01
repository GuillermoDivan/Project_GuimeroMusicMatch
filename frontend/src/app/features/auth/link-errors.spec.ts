import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { throwError } from 'rxjs';
import { AuthApiService } from '../../core/auth/api/auth-api.service';
import { AdminInvitationComponent } from './admin-invitation/admin-invitation.component';
import { ResetPasswordComponent } from './password-recovery/reset-password.component';

describe('Errores de enlaces de cuenta', () => {
  const api = {
    resetPassword: vi.fn(),
    acceptAdminInvitation: vi.fn(),
  };
  beforeEach(() => {
    vi.clearAllMocks();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AuthApiService, useValue: api },
        { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: { get: () => 'token' } } } }],
    });
  });

  it.each([0, 500, 503])('distingue fallo de conexión o servicio (%s) al cambiar contraseña', status => {
    api.resetPassword.mockReturnValue(throwError(() => new HttpErrorResponse({ status })));
    const component = TestBed.createComponent(ResetPasswordComponent).componentInstance;
    component['form'].setValue({ password: 'password123', confirmation: 'password123' });
    component['submit']();
    expect(component['errorMessage']()).toContain('Inténtalo de nuevo');
    expect(component['errorMessage']()).not.toContain('venció');
  });

  it.each([0, 500, 503])('distingue fallo de conexión o servicio (%s) al aceptar invitación', status => {
    api.acceptAdminInvitation.mockReturnValue(throwError(() => new HttpErrorResponse({ status })));
    const component = TestBed.createComponent(AdminInvitationComponent).componentInstance;
    component['form'].setValue({ name: 'Ana', password: 'password123', confirmation: 'password123' });
    component['submit']();
    expect(component['errorMessage']()).toContain('Inténtalo de nuevo');
    expect(component['errorMessage']()).not.toContain('venció');
  });

  it('informa un rechazo de datos sin mostrar el contenido arbitrario del servidor', () => {
    api.resetPassword.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 400, error: { message: 'secreto' } })));
    const component = TestBed.createComponent(ResetPasswordComponent).componentInstance;
    component['form'].setValue({ password: 'password123', confirmation: 'password123' });
    component['submit']();
    expect(component['errorMessage']()).toContain('Revisa');
    expect(component['errorMessage']()).not.toContain('secreto');
  });
});
