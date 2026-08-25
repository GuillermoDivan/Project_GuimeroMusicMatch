/*
import { SessionService } from './session.service';

describe('SessionService', () => {
  beforeEach(() => sessionStorage.clear());

  it('guarda la sesión en sessionStorage y actualiza sus signals', () => {
    const service = new SessionService();
    service.setSession({ token: 'jwt-token', userId: 42 });

    expect(service.isAuthenticated()).toBe(true);
    expect(service.token()).toBe('jwt-token');
    expect(service.userId()).toBe(42);
    expect(localStorage.length).toBe(0);
    expect(sessionStorage.getItem('musicmatch.session')).toContain('jwt-token');
  });

  it('recupera una sesión válida al inicializarse y permite cerrarla', () => {
    sessionStorage.setItem('musicmatch.session', JSON.stringify({ token: 'stored', userId: 7 }));
    const service = new SessionService();

    expect(service.session()).toEqual({ token: 'stored', userId: 7 });
    service.clear();
    expect(service.isAuthenticated()).toBe(false);
    expect(sessionStorage.getItem('musicmatch.session')).toBeNull();
  });

  it('descarta datos persistidos que no son una sesión válida', () => {
    sessionStorage.setItem('musicmatch.session', '{contenido roto');
    const service = new SessionService();

    expect(service.session()).toBeNull();
    expect(sessionStorage.getItem('musicmatch.session')).toBeNull();
  });
});
*/
