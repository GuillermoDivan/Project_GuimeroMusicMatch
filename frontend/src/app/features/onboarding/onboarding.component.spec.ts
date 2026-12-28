import { provideHttpClient, withXhr, HttpErrorResponse } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { SessionService } from '../../core/auth/session/session.service';
import { appEnvironment } from '../../core/config/app-environment';
import { preferences, user } from '../../core/models/integration-fixtures.spec-helper';
import { OnboardingComponent } from './onboarding.component';
import { Subject } from 'rxjs';
import { PreferencesApiService } from '../../core/api/user/preferences-api.service';
import { AuthApiService } from '../../core/auth/api/auth-api.service';

describe('OnboardingComponent recorrido cliente', () => {
  let http: HttpTestingController;
  const base = appEnvironment.apiBaseUrl;
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideHttpClient(withXhr()), provideHttpClientTesting(), provideRouter([])] });
    TestBed.inject(SessionService).setSession({ token: 'jwt', refreshToken: 'r', userId: 7, role: 'USER' });
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => { http.verify(); vi.restoreAllMocks(); });
  const open = (status = 404) => {
    const fixture = TestBed.createComponent(OnboardingComponent); fixture.detectChanges();
    http.expectOne(`${base}/users/id/7`).flush(user());
    const pref = http.expectOne(`${base}/preferences/id/7`);
    status === 200 ? pref.flush(preferences()) : pref.flush({}, { status, statusText: 'Error' });
    if (status === 404) fixture.componentInstance['preferencesForm'].controls.distance.setValue('CERCA');
    fixture.detectChanges();
    return fixture;
  };
  it('presenta el selector de imagen con etiqueta española accesible', () => {
    const fixture = open();
    const input = fixture.nativeElement.querySelector('input[type=file]') as HTMLInputElement;
    expect(input.getAttribute('aria-label')).toBe('Seleccionar imagen');
    expect(fixture.nativeElement.textContent).toContain('Seleccionar imagen');
  });
  it.each([404, 200])('saves full profile and %s preferences with default/frontend/media/absolute preview', status => {
    const fixture = open(status); const component = fixture.componentInstance;
    expect(component['imageUrl']('/default-avatar.svg')).toBe('/default-avatar.svg');
    component['chooseAvatar']('url'); expect(component['profileForm'].controls.photo.value).toBe('');
    component['chooseAvatar']('spotify'); expect(component['profileForm'].controls.photo.value).toBe('/default-avatar.svg');
    component['chooseAvatar']('default');
    component['saveProfile'](); http.expectOne(`${base}/users/id/7`).flush(user());
    expect(component['step']()).toBe(2);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Preferencias de match');
    component['preferencesForm'].patchValue({ female: true }); component['savePreferences']();
    const save = http.expectOne(`${base}/preferences${status === 404 ? '/7' : ''}`);
    expect(save.request.method).toBe(status === 404 ? 'POST' : 'PUT'); save.flush(preferences());
    expect(TestBed.inject(Router).navigate).toHaveBeenCalledWith(['/matches']);
  });
  it('renders unlinked profile and missing profile states without calling preferences', () => {
    const fixture = TestBed.createComponent(OnboardingComponent); fixture.detectChanges();
    http.expectOne(`${base}/users/id/7`).flush({ ...user(), spotifyLinked: false }); fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Vincular Spotify');
    fixture.componentInstance['linkSpotify'](); http.expectOne(`${base}/users/spotify/link`).flush({}, { status: 403, statusText: 'Error' }); fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role=alert]')).not.toBeNull();
  });
  it('keeps API errors visible, validates selections/ages and never announces failed saves', () => {
    const fixture = open(); const component = fixture.componentInstance;
    component['savePreferences'](); expect(component['errorMessage']()).toContain('Selecciona');
    component['preferencesForm'].patchValue({ female: true, minAge: 101 }); component['savePreferences']();
    expect(component['errorMessage']()).toContain('rango de edad');
    component['preferencesForm'].patchValue({ minAge: 18 }); component['savePreferences']();
    http.expectOne(`${base}/preferences/7`).flush({ message: 'Preferencias rechazadas' }, { status: 403, statusText: 'Error' });
    expect(component['errorMessage']()).toBe('No se pudieron guardar tus preferencias.');
    component['profileForm'].controls.name.setValue(''); component['saveProfile'](); http.expectNone(`${base}/users/id/7`);
    component['profileForm'].controls.name.setValue('Ana'); component['saveProfile']();
    http.expectOne(`${base}/users/id/7`).error(new ProgressEvent('error'));
    expect(component['errorMessage']()).toContain('servidor');
  });
  it('uploads confirmed multipart photo, handles invalid/large rejection and revokes logout from onboarding', () => {
    const fixture = open(); const component = fixture.componentInstance;
    for (const status of [200, 400, 413]) {
      const file = new File(['data'], 'test.png', { type: 'image/png' });
      component['uploadPhoto']({ target: { files: [file] } } as unknown as Event);
      const upload = http.expectOne(`${base}/users/7/photo`); expect(upload.request.body.get('file')).toBe(file);
      status === 200 ? upload.flush({ ...user(), photo: '/media/profile-images/ok.png' }) : upload.flush({ message: 'Imagen rechazada' }, { status, statusText: 'Error' });
      expect(component['profileForm'].controls.photo.value).toBe('/media/profile-images/ok.png');
    }
    component['logout'](); expect(TestBed.inject(SessionService).session()).toBeNull(); http.expectOne(`${base}/users/logout`).flush(null);
  });
  it('distinguishes missing preferences from load error, handles unlinked profile/link error safely', () => {
    const fixture = open(500); const component = fixture.componentInstance;
    expect(component['errorMessage']()).toContain('preferencias');
    component['preferencesForm'].patchValue({ female: true }); component['savePreferences']();
    http.expectNone(`${base}/preferences/7`);
    component['linkSpotify'](); http.expectOne(`${base}/users/spotify/link`).flush({ authorizationPath: '//untrusted.test' });
    expect(component['errorMessage']()).toContain('no válida');
    component['linkSpotify'](); http.expectOne(`${base}/users/spotify/link`).flush({}, { status: 500, statusText: 'Error' });
    expect(component['linking']()).toBe(false);
    expect(component['apiError'](new HttpErrorResponse({ status: 401 }), 'fallback')).toContain('caducó');
    expect(component['apiError']({}, 'fallback')).toBe('fallback');
  });
  for (const action of ['savePreferences', 'linkSpotify'] as const) {
    it.each(['logout-destroy', 'destroy', 'replace'])('ARI034-01 %s abandons onboarding before late ' + action, abandonment => {
      const fixture = open(); const component = fixture.componentInstance;
      const pending = new Subject<any>();
      if (action === 'savePreferences') {
        component['preferencesForm'].patchValue({ female: true });
        vi.spyOn(TestBed.inject(PreferencesApiService), 'create').mockReturnValue(pending);
      } else vi.spyOn(TestBed.inject(AuthApiService), 'linkSpotify').mockReturnValue(pending);
      const navigate = vi.mocked(TestBed.inject(Router).navigate);
      component[action](); expect(pending.observed).toBe(true);
      if (abandonment === 'logout-destroy') {
        component['logout'](); http.expectOne(`${base}/users/logout`).flush(null);
        expect(pending.observed).toBe(false);
      }
      if (abandonment !== 'replace') {
        fixture.destroy(); expect(pending.observed).toBe(false);
      }
      const session = TestBed.inject(SessionService);
      const accountB = { token: 'account-B', refreshToken: 'refresh-B', userId: 9, role: 'ADMIN' as const };
      session.setSession(accountB); expect(pending.observed).toBe(false);
      const calls = [...navigate.mock.calls];
      pending.next(action === 'savePreferences' ? preferences() : { authorizationPath: '/oauth2/authorization/spotify' }); pending.complete();
      expect(session.session()).toEqual(accountB); expect(navigate.mock.calls).toEqual(calls);
    });
  }
});
