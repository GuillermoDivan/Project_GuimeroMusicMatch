import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { SessionService } from '../../../core/auth/session/session.service';
import { CallbackComponent } from './callback.component';

describe('CallbackComponent', () => {
  let fixture: ComponentFixture<CallbackComponent>;
  const session = { setSession: vi.fn() };

  beforeEach(async () => {
    session.setSession.mockClear();
    await TestBed.configureTestingModule({
      imports: [CallbackComponent],
      providers: [
        { provide: SessionService, useValue: session },
        provideRouter([]),
      ],
    }).compileComponents();
  });

  it('limpia el fragmento, guarda la sesión y navega al onboarding', () => {
    window.location.hash = '#token=jwt-value&refresh=refresh-value&userId=123&role=USER';
    const replaceState = vi.spyOn(window.history, 'replaceState');
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    fixture = TestBed.createComponent(CallbackComponent);
    fixture.detectChanges();

    expect(replaceState).toHaveBeenCalledWith(null, '', '/');
    expect(session.setSession).toHaveBeenCalledWith({ token: 'jwt-value', refreshToken: 'refresh-value', userId: 123, role: 'USER' });
    expect(navigate).toHaveBeenCalledWith(['/onboarding']);
    replaceState.mockRestore();
  });

  it('muestra el error recibido sin crear una sesión', () => {
    window.location.hash = '#error=access_denied';
    fixture = TestBed.createComponent(CallbackComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Cancelaste la conexión con Spotify.');
    expect(session.setSession).not.toHaveBeenCalled();
    expect(window.location.hash).toBe('');
  });

  it('no muestra códigos desconocidos recibidos de Spotify', () => {
    window.location.hash = '#error=private_error_code';
    fixture = TestBed.createComponent(CallbackComponent);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('No se pudo conectar Spotify. Inténtalo de nuevo.');
    expect(fixture.nativeElement.textContent).not.toContain('private_error_code');
  });
});
