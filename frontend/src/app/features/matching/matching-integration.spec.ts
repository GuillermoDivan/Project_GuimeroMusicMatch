import { provideHttpClient, withXhr } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter, Router } from '@angular/router';
import { Subject, defer, of } from 'rxjs';
import { MatchingApiService } from '../../core/api/matching/matching-api.service';
import { SessionService } from '../../core/auth/session/session.service';
import { appEnvironment } from '../../core/config/app-environment';
import { match, page, user } from '../../core/models/integration-fixtures.spec-helper';
import { MatchListComponent } from './match-list/match-list.component';
import { MatchDetailComponent } from './match-detail/match-detail.component';
import { compatibilityLabel } from './shared/compatibility-label';

describe('Matching integración cliente Page/errores', () => {
  let http: HttpTestingController;
  const base = appEnvironment.apiBaseUrl;
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideHttpClient(withXhr()), provideHttpClientTesting(), provideRouter([]), { provide: ActivatedRoute, useValue: { snapshot: { paramMap: new Map([['id', '1']]) } } }] });
    TestBed.inject(SessionService).setSession({ token: 'jwt', refreshToken: 'r', userId: 7, role: 'USER' });
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => { http.verify(); vi.restoreAllMocks(); });
  const list = (number = 0) => http.expectOne(`${base}/matches/users/7?page=${number}&size=20&sort=dateOfMatch,desc`);
  it('retains >20 matches and page metadata, returns to0, respects borders and later links', () => {
    const fixture = TestBed.createComponent(MatchListComponent); fixture.detectChanges();
    const component = fixture.componentInstance;
    http.expectOne(`${base}/generatematches/7`).flush([]);
    const first = page(Array.from({ length: 20 }, (_, i) => match(i + 1)), 0, 21);
    list().flush(first); fixture.detectChanges();
    expect(component['page']()).toEqual(first);
    expect(fixture.nativeElement.querySelectorAll('article')).toHaveLength(20);
    component['move'](-1); http.expectNone(`${base}/matches/users/7?page=-1&size=20&sort=dateOfMatch,desc`);
    component['move'](1); list(1).flush(page([match(21)], 1, 21)); fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('a[href="/matches/21"]')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('a[href="/chats/21"]')).not.toBeNull();
    component['move'](1); http.expectNone(`${base}/matches/users/7?page=2&size=20&sort=dateOfMatch,desc`);
    component['move'](-1); list().flush(first);
    expect(component['page']()!.number).toBe(0);
    expect(component['other'](match()).userId).toBe(8);
    expect(component['other']({ ...match(), user1: user(9) }).userId).toBe(9);
    expect([50, 55, 71, 81, 91].map(score => component['compatibilityLabel'](score))).toEqual(['No desafinan', 'Notas similares', 'Buenos acordes', 'Ritmo perfecto', 'Melodías gemelas']);
  });
  it.each([403, 500, 0])('generation error %s is not empty success, retry clears old notice', status => {
    const fixture = TestBed.createComponent(MatchListComponent); fixture.detectChanges();
    const component = fixture.componentInstance;
    const generate = http.expectOne(`${base}/generatematches/7`);
    status ? generate.flush({ message: 'Generación rechazada' }, { status, statusText: 'Error' }) : generate.error(new ProgressEvent('error'));
    list().flush(page(status === 403 ? [] : [match()])); fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('No pudimos generar matches. Puedes reintentar.');
    expect(fixture.nativeElement.textContent).not.toContain('Generación rechazada');
    expect(component['generationError']()).not.toBe('');
    expect(component['notice']()).toBe('');
    component['refresh'](true); http.expectOne(`${base}/generatematches/7`).flush([]); list().flush(page([match()]));
    expect(component['generationError']()).toBe('');
  });
  it('cancels old pages and retries failed page without mislabelling old results', () => {
    const fixture = TestBed.createComponent(MatchListComponent); fixture.detectChanges();
    const component = fixture.componentInstance;
    http.expectOne(`${base}/generatematches/7`).flush([]);
    const old = list(); component['refresh'](); expect(old.cancelled).toBe(true);
    list().flush(page([match()], 0, 21)); component['move'](1);
    list(1).flush('fallo', { status: 500, statusText: 'Error' });
    expect(component['page']()).toBeNull(); expect(component['matches']()).toEqual([]);
    component['refresh'](); list(1).flush(page([match(21)], 1, 21));
    expect(component['page']()!.number).toBe(1);
  });
  it.each(['closeMatch', 'blockMatch'] as const)('shows %s failure with profile still visible and navigates only after success', action => {
    const fixture = TestBed.createComponent(MatchDetailComponent); fixture.detectChanges();
    const component = fixture.componentInstance;
    http.expectOne(`${base}/matches/1`).flush(match()); fixture.detectChanges();
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    const back = vi.spyOn(history, 'back').mockImplementation(() => undefined);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const url = action === 'closeMatch' ? `${base}/matches/1` : `${base}/users/7/ban/1`;
    component[action](); http.expectOne(url).flush('fallo', { status: 403, statusText: 'Forbidden' }); fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('No pudimos');
    expect(fixture.nativeElement.textContent).toContain('Persona 8'); expect(back).not.toHaveBeenCalled();
    expect(navigate).not.toHaveBeenCalled();
    component[action](); expect(component['errorMessage']()).toBe(''); http.expectOne(url).flush(null, { status: 204, statusText: 'No Content' });
    expect(navigate).toHaveBeenCalledWith(['/matches']); expect(back).not.toHaveBeenCalled();
    expect([50, 55, 71, 81, 91].map(score => component['compatibilityLabel'](score))).toEqual(['No desafinan', 'Notas similares', 'Buenos acordes', 'Ritmo perfecto', 'Melodías gemelas']);
  });
  for (const action of ['closeMatch', 'blockMatch'] as const) {
    it.each(['logout-destroy', 'destroy', 'replace'])('F01 prevents late ' + action + ' callbacks after %s', abandonment => {
      const fixture = TestBed.createComponent(MatchDetailComponent); fixture.detectChanges();
      const component = fixture.componentInstance; http.expectOne(`${base}/matches/1`).flush(match());
      const pending = new Subject<void>(); const api = TestBed.inject(MatchingApiService);
      vi.spyOn(api, action === 'closeMatch' ? 'close' : 'block').mockReturnValue(pending);
      vi.spyOn(window, 'confirm').mockReturnValue(true);
      const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      const back = vi.spyOn(history, 'back').mockImplementation(() => undefined);
      component[action](); expect(component['actionPending']()).toBe(true);
      const session = TestBed.inject(SessionService);
      if (abandonment === 'logout-destroy') { session.clear(); expect(pending.observed).toBe(false); }
      if (abandonment !== 'replace') { fixture.destroy(); expect(pending.observed).toBe(false); }
      const accountB = { token: 'account-B', refreshToken: 'refresh-B', userId: 9, role: 'ADMIN' as const };
      session.setSession(accountB); expect(pending.observed).toBe(false);
      pending.next(); pending.complete();
      expect(session.session()).toEqual(accountB); expect(navigate).not.toHaveBeenCalled(); expect(back).not.toHaveBeenCalled();
    });
  }

  it('lista y detalle consumen directamente la misma clasificación y muestran sus bordes', () => {
    const listFixture = TestBed.createComponent(MatchListComponent); listFixture.detectChanges();
    http.expectOne(`${base}/generatematches/7`).flush([]); list().flush(page([match()]));
    const detailFixture = TestBed.createComponent(MatchDetailComponent); detailFixture.detectChanges();
    http.expectOne(`${base}/matches/1`).flush(match());
    const listComponent = listFixture.componentInstance; const detailComponent = detailFixture.componentInstance;
    expect(listComponent['compatibilityLabel']).toBe(compatibilityLabel);
    expect(detailComponent['compatibilityLabel']).toBe(compatibilityLabel);
    for (const [score, label] of [
      [54.99, 'No desafinan'], [55, 'Notas similares'], [55.01, 'Notas similares'],
      [70.99, 'Notas similares'], [71, 'Buenos acordes'], [71.01, 'Buenos acordes'],
      [80.99, 'Buenos acordes'], [81, 'Ritmo perfecto'], [81.01, 'Ritmo perfecto'],
      [90.99, 'Ritmo perfecto'], [91, 'Melodías gemelas'], [91.01, 'Melodías gemelas'],
    ] as const) {
      const item = { ...match(), compatibilityPercentage: score };
      listComponent['matches'].set([item]); detailComponent['match'].set(item);
      listFixture.detectChanges(); detailFixture.detectChanges();
      expect(listFixture.nativeElement.querySelector('.card-meta span').textContent).toBe(label);
      expect(detailFixture.nativeElement.querySelector('.hero-copy .eyebrow').textContent).toBe(label);
    }
  });

  it.each(['logout', 'destroy', 'replace', 'logout-replace-rotate'])('AR041-01 captura al construir y no suscribe carga inicial tardía tras %s', abandonment => {
    const fixture = TestBed.createComponent(MatchDetailComponent);
    const session = TestBed.inject(SessionService);
    const subscribed = vi.fn();
    vi.spyOn(TestBed.inject(MatchingApiService), 'getById').mockReturnValue(defer(() => { subscribed(); return of(match()); }));
    if (abandonment.startsWith('logout')) session.clear();
    if (abandonment === 'destroy') fixture.destroy();
    if (abandonment.includes('replace')) session.setSession({ token: 'B', refreshToken: 'rB', userId: 9, role: 'USER' });
    if (abandonment.endsWith('rotate')) expect(session.rotate({ ...session.session()!, token: 'B-renewed' }, session.generation())).toBe(true);
    fixture.componentInstance.ngOnInit();
    expect(subscribed).not.toHaveBeenCalled();
    expect(fixture.componentInstance['match']()).toBeNull();
  });

  for (const action of ['closeMatch', 'blockMatch'] as const) {
    it.each(['logout-replace', 'destroy', 'replace', 'replace-rotate'])('AR041-01 no suscribe nueva acción ' + action + ' de una vista abandonada por %s', abandonment => {
      const fixture = TestBed.createComponent(MatchDetailComponent); fixture.detectChanges();
      http.expectOne(`${base}/matches/1`).flush(match());
      const session = TestBed.inject(SessionService); const subscribed = vi.fn();
      const api = TestBed.inject(MatchingApiService);
      vi.spyOn(api, action === 'closeMatch' ? 'close' : 'block').mockReturnValue(defer(() => { subscribed(); return of(undefined); }));
      vi.spyOn(window, 'confirm').mockReturnValue(true);
      const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      if (abandonment.startsWith('logout')) session.clear();
      if (abandonment === 'destroy') fixture.destroy();
      else session.setSession({ token: 'B', refreshToken: 'rB', userId: 9, role: 'USER' });
      if (abandonment.endsWith('rotate')) expect(session.rotate({ ...session.session()!, token: 'B-renewed' }, session.generation())).toBe(true);
      fixture.componentInstance[action]();
      expect(subscribed).not.toHaveBeenCalled();
      expect(navigate).not.toHaveBeenCalled();
    });
  }

  it('AR041-01 la rotación de credenciales de la sesión vigente no invalida la carga ni la acción pendiente', () => {
    const session = TestBed.inject(SessionService); const pending = new Subject<ReturnType<typeof match>>();
    const api = TestBed.inject(MatchingApiService);
    vi.spyOn(api, 'getById').mockReturnValue(pending);
    const fixture = TestBed.createComponent(MatchDetailComponent); fixture.detectChanges();
    expect(pending.observed).toBe(true);
    expect(session.rotate({ ...session.session()!, token: 'renewed' }, session.generation())).toBe(true);
    expect(pending.observed).toBe(true); pending.next(match()); pending.complete();
    expect(fixture.componentInstance['match']()?.matchId).toBe(1);
    const closing = new Subject<void>(); vi.spyOn(api, 'close').mockReturnValue(closing);
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture.componentInstance['closeMatch'](); expect(closing.observed).toBe(true);
    expect(session.rotate({ ...session.session()!, token: 'renewed-again' }, session.generation())).toBe(true);
    expect(closing.observed).toBe(true); closing.next(); closing.complete();
    expect(navigate).toHaveBeenCalledWith(['/matches']);
  });
});
