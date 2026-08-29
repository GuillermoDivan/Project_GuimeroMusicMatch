import { HttpErrorResponse } from '@angular/common/http';
import { apiMessage, authErrorMessage } from './auth-error';

describe('auth error messages', () => {
  it('handles transport, validation, authentication, conflict and API errors', () => {
    expect(authErrorMessage(new Error('offline'), 'login')).toContain('servidor');
    expect(authErrorMessage(new HttpErrorResponse({ status: 0 }), 'login')).toContain('disponible');
    expect(authErrorMessage(new HttpErrorResponse({ status: 400, error: { message: 'Bad data' } }), 'register')).toBe('Bad data');
    expect(authErrorMessage(new HttpErrorResponse({ status: 400 }), 'register')).toContain('válidos');
    expect(authErrorMessage(new HttpErrorResponse({ status: 401 }), 'login')).toContain('contraseña');
    expect(authErrorMessage(new HttpErrorResponse({ status: 401 }), 'link')).toContain('caducado');
    expect(authErrorMessage(new HttpErrorResponse({ status: 409 }), 'register')).toContain('existe');
    expect(authErrorMessage(new HttpErrorResponse({ status: 500, error: { message: 'Server error' } }), 'link')).toBe('Server error');
    expect(authErrorMessage(new HttpErrorResponse({ status: 500 }), 'link')).toContain('inesperado');
  });

  it('only exposes non-empty API messages', () => {
    expect(apiMessage(new HttpErrorResponse({ status: 400, error: { message: ' message ' } }))).toBe(' message ');
    expect(apiMessage(new HttpErrorResponse({ status: 400, error: { message: '   ' } }))).toBeNull();
    expect(apiMessage(new Error('not an HTTP error'))).toBeNull();
  });
});
