import { provideHttpClient, withXhr } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { SessionService } from '../../core/auth/session/session.service';
import { appEnvironment } from '../../core/config/app-environment';
import { preferences, user } from '../../core/models/integration-fixtures.spec-helper';
import { profileImageUrl } from '../../core/models/profile-image';
import { ProfileComponent } from './profile.component';
import { Subject } from 'rxjs';
import { UserApiService } from '../../core/api/user/user-api.service';
import { AuthApiService } from '../../core/auth/api/auth-api.service';

describe('ProfileComponent preferencias/blocked/imagen/sesión', () => {
  let http: HttpTestingController;
  const base = appEnvironment.apiBaseUrl;
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideHttpClient(withXhr()), provideHttpClientTesting(), provideRouter([])] });
    TestBed.inject(SessionService).setSession({ token: 'jwt', refreshToken: 'r', userId: 7, role: 'USER' });
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => { http.verify(); vi.restoreAllMocks(); });
  const prefUrl = `${base}/preferences/id/7`;
  const open = (status = 200, blockedStatus = 200) => {
    const fixture = TestBed.createComponent(ProfileComponent); fixture.detectChanges();
    http.expectOne(`${base}/users/id/7`).flush(user());
    const pref = http.expectOne(prefUrl);
    status === 200 ? pref.flush(preferences()) : status ? pref.flush({}, { status, statusText: 'Error' }) : pref.error(new ProgressEvent('error'));
    if (status === 404) fixture.componentInstance['preferencesForm'].controls.distance.setValue('CERCA');
    const blocked = http.expectOne(`${base}/users/bannedlist/7`);
    blockedStatus === 200 ? blocked.flush([]) : blocked.flush({}, { status: blockedStatus, statusText: 'Error' });
    fixture.detectChanges(); return fixture;
  };
  it('ofrece un control de imagen etiquetado en español sin texto nativo visible', () => {
    const fixture = open();
    const input = fixture.nativeElement.querySelector('input[type=file]') as HTMLInputElement;
    expect(input.getAttribute('aria-label')).toBe('Seleccionar imagen');
    expect(input.classList.contains('file-input')).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Seleccionar imagen');
  });
  it.each([403, 500, 0])('GET preferences %s prevents blind POST and distinguishes blocked error from empty', status => {
    const fixture = open(status, 500); const component = fixture.componentInstance;
    component['savePreferences'](); http.expectNone(request => request.method === 'POST');
    expect(fixture.nativeElement.textContent).not.toContain('No tienes personas bloqueadas.');
    expect(fixture.nativeElement.textContent).toContain('Reintentar bloqueados');
    component['loadPreferences'](); http.expectOne(prefUrl).flush(preferences());
    component['preferencesForm'].controls.minAge.setValue(25);
    component['savePreferences'](); const update = http.expectOne(`${base}/preferences`);
    expect(update.request.method).toBe('PUT'); expect(update.request.body.minAge).toBe(25);
    update.flush({ ...preferences(), minAge: 25 });
    expect(component['preferences']()!.minAge).toBe(25);
    component['loadBlocked'](); http.expectOne(`${base}/users/bannedlist/7`).flush([]); fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('No tienes personas bloqueadas.');
  });
  it('creates only after404, validates18–100/range and confirms save only after response', () => {
    const fixture = open(404); const component = fixture.componentInstance;
    for (const [minAge, maxAge] of [[17, 45], [18, 101], [50, 30]]) {
      component['preferencesForm'].patchValue({ minAge, maxAge }); component['savePreferences']();
      http.expectNone(request => ['POST', 'PUT'].includes(request.method));
      expect(component['errorMessage']()).toContain('rango de edad');
    }
    component['preferencesForm'].patchValue({ minAge: 18, maxAge: 100 }); component['savePreferences']();
    const create = http.expectOne(`${base}/preferences/7`); expect(create.request.method).toBe('POST'); expect(component['notice']()).toBe('');
    create.flush({}, { status: 500, statusText: 'Error' }); expect(component['notice']()).toBe('');
    component['savePreferences'](); http.expectOne(`${base}/preferences/7`).flush(preferences());
    expect(component['notice']()).toBe('Preferencias guardadas.');
  });
  it('updates profile from confirmed DTO and handles save failure without false notice', () => {
    const fixture = open(); const component = fixture.componentInstance;
    component['profileForm'].controls.name.setValue('Editado'); component['saveProfile']();
    http.expectOne(`${base}/users/id/7`).flush({ ...user(), name: 'Editado' });
    expect(component['profile']()?.name).toBe('Editado');
    component['saveProfile'](); http.expectOne(`${base}/users/id/7`).flush({}, { status: 403, statusText: 'Error' });
    expect(component['notice']()).toBe(''); expect(component['errorMessage']()).toContain('No pudimos guardar');
    component['profileForm'].controls.name.setValue(''); component['saveProfile'](); http.expectNone(`${base}/users/id/7`);
  });
  it('uploads multipart file and preserves confirmed photo after invalid/oversized rejection', () => {
    const fixture = open(); const component = fixture.componentInstance;
    for (const [name, type, size, status] of [['ok.png', 'image/png', 3, 200], ['bad.txt', 'text/plain', 3, 400], ['large.png', 'image/png', 5 * 1024 * 1024 + 1, 413]] as const) {
      const file = new File([new Uint8Array(size)], name, { type });
      component['uploadPhoto']({ target: { files: [file] } } as unknown as Event);
      const upload = http.expectOne(`${base}/users/7/photo`);
      expect(upload.request.body.get('file')).toBe(file);
      status === 200 ? upload.flush({ ...user(), photo: '/media/profile-images/ok.png' }) : upload.flush({}, { status, statusText: 'Error' });
      expect(component['profileForm'].controls.photo.value).toBe('/media/profile-images/ok.png');
      if (status !== 200) expect(component['errorMessage']()).toContain('imagen');
    }
    expect([null, '/default-avatar.svg', '/media/profile-images/ok.png', 'https://images.example/a.png'].map(profileImageUrl)).toEqual(['/default-avatar.svg', '/default-avatar.svg', `${base}/media/profile-images/ok.png`, 'https://images.example/a.png']);
    expect(component['imageUrl']('/default-avatar.svg')).toBe('/default-avatar.svg');
  });
  it('unbans, exposes errors, and logout revokes even after network error', () => {
    const fixture = open(); const component = fixture.componentInstance;
    vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValue(true);
    component['unban'](user(8)); component['unban'](user(8));
    http.expectOne(`${base}/users/7/unban/8`).flush({}, { status: 500, statusText: 'Error' });
    component['blocked'].set([user(8)]); component['unban'](user(8)); http.expectOne(`${base}/users/7/unban/8`).flush(null);
    expect(component['blocked']()).toEqual([]);
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    component['logout'](); expect(TestBed.inject(SessionService).session()).toBeNull();
    http.expectOne(`${base}/users/logout`).flush({}, { status: 500, statusText: 'Error' });
  });
  it('deactivates only on confirmed request and reports failures', () => {
    const fixture = open(); const component = fixture.componentInstance;
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    component['deactivate'](); http.expectOne(`${base}/users/id/7`).flush({}, { status: 500, statusText: 'Error' });
    expect(TestBed.inject(SessionService).isAuthenticated()).toBe(true);
    component['deactivate'](); const remove = http.expectOne(`${base}/users/id/7`); expect(remove.request.method).toBe('DELETE'); remove.flush(null);
    expect(TestBed.inject(SessionService).isAuthenticated()).toBe(false);
  });
  it.each(['//evil.test', '/\\evil.test', '/oauth2/authorization/spotify?x=%0d%0aHeader:yes', 'javascript:alert(1)'])('rechaza destino manipulado en perfil %s', authorizationPath => {
    const fixture = open();
    fixture.componentInstance['linkSpotify']();
    http.expectOne(`${base}/users/spotify/link`).flush({ authorizationPath });
    expect(fixture.componentInstance['errorMessage']()).toContain('no válida');
  });
  for (const action of ['deactivate', 'linkSpotify'] as const) {
    it.each(['logout-destroy', 'destroy', 'replace'])('ARI034-01 %s abandons profile before late ' + action, abandonment => {
      const fixture = open(); const component = fixture.componentInstance;
      const pending = new Subject<any>();
      if (action === 'deactivate') {
        vi.spyOn(window, 'confirm').mockReturnValue(true);
        vi.spyOn(TestBed.inject(UserApiService), 'toggleActive').mockReturnValue(pending);
      } else vi.spyOn(TestBed.inject(AuthApiService), 'linkSpotify').mockReturnValue(pending);
      const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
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
      session.setSession(accountB);
      expect(pending.observed).toBe(false);
      const calls = [...navigate.mock.calls];
      pending.next(action === 'deactivate' ? undefined : { authorizationPath: '/oauth2/authorization/spotify' }); pending.complete();
      expect(session.session()).toEqual(accountB); expect(navigate.mock.calls).toEqual(calls);
    });
  }
});
