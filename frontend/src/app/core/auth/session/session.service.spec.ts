import { SessionService } from './session.service';

describe('SessionService', () => {
  beforeEach(() => localStorage.clear());

  it('guarda la sesión en localStorage y actualiza sus signals', () => {
    const service = new SessionService();
    service.setSession({ token: 'jwt-token', refreshToken: 'refresh-token', userId: 42, role: 'USER' });

    expect(service.isAuthenticated()).toBe(true);
    expect(service.token()).toBe('jwt-token');
    expect(service.userId()).toBe(42);
    expect(localStorage.getItem('musicmatch.session')).toContain('jwt-token');
  });

  it('recupera una sesión válida al inicializarse y permite cerrarla', () => {
    localStorage.setItem('musicmatch.session', JSON.stringify({ token: 'stored', refreshToken: 'stored-refresh', userId: 7, role: 'ADMIN' }));
    const service = new SessionService();

    expect(service.session()).toEqual({ token: 'stored', refreshToken: 'stored-refresh', userId: 7, role: 'ADMIN' });
    service.clear();
    expect(service.isAuthenticated()).toBe(false);
    expect(localStorage.getItem('musicmatch.session')).toBeNull();
  });

  it('descarta datos persistidos que no son una sesión válida', () => {
    localStorage.setItem('musicmatch.session', '{contenido roto');
    const service = new SessionService();

    expect(service.session()).toBeNull();
    expect(localStorage.getItem('musicmatch.session')).toBeNull();
  });

  it('rechaza sesiones incompletas y datos persistidos con campos inválidos', () => {
    const service = new SessionService();

    expect(() => service.setSession({ token: '', refreshToken: 'refresh', userId: 1, role: 'USER' })).toThrow();

    localStorage.setItem('musicmatch.session', JSON.stringify({ token: 'token', refreshToken: '', userId: 1, role: 'USER' }));
    expect(new SessionService().session()).toBeNull();
    expect(localStorage.getItem('musicmatch.session')).toBe(JSON.stringify({ token: 'token', refreshToken: '', userId: 1, role: 'USER' }));
  });
});
