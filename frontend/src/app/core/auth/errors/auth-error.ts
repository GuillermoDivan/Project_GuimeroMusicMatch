import { HttpErrorResponse } from '@angular/common/http';

export function authErrorMessage(error: unknown, action: 'login' | 'register' | 'link'): string {
  if (!(error instanceof HttpErrorResponse)) return 'No pudimos conectar con el servidor. Inténtalo de nuevo.';
  if (error.status === 0) return 'El servidor no está disponible. Revisa tu conexión e inténtalo de nuevo.';
  if (error.status === 400) return apiMessage(error) ?? 'Los datos enviados no son válidos. Revisa el formulario.';
  if (error.status === 401) {
    return action === 'login'
      ? 'El correo o la contraseña no son correctos.'
      : 'Tu sesión ha caducado. Vuelve a iniciar sesión.';
  }
  if (action === 'register' && error.status === 409) return 'Ya existe una cuenta con ese correo.';
  return apiMessage(error) ?? 'Ha ocurrido un error inesperado. Inténtalo de nuevo.';
}

export function apiMessage(error: unknown): string | null {
  if (!(error instanceof HttpErrorResponse)) return null;
  const body = error.error as { code?: unknown } | null;
  if (error.status === 409 && body?.code === 'DISTANCE_REQUIRED') return 'Elige un radio en tu perfil.';
  if (error.status === 409 && body?.code === 'LOCATION_REQUIRED') return 'Actualiza tu ubicación en tu perfil.';
  return null;
}
