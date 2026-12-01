import { HttpHeaders, HttpResponse, provideHttpClient, withXhr } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { LocationControlComponent } from './location-control.component';
import { SessionService } from '../../core/auth/session/session.service';
import { GeolocationService } from '../../core/api/location/geolocation.service';
import { LocationApiService } from '../../core/api/location/location-api.service';
import { LocationStatus } from '../../core/models/location-status';
import { appEnvironment } from '../../core/config/app-environment';
import { Subject } from 'rxjs';

const tag = '"123e4567-e89b-12d3-a456-426614174000"';
const absent: LocationStatus = { available: false, receivedAt: null, expiresAt: null };
const present: LocationStatus = { available: true, receivedAt: '2026-10-21T00:00:00Z', expiresAt: '2026-11-20T00:00:00Z' };
const point = { coords: { latitude: 12.345678, longitude: -76.543219 } } as GeolocationPosition;
describe('Ubicación consentida: sensor simulado, sin GPS real', () => {
  let http: HttpTestingController;
  let success: (p: GeolocationPosition) => void;
  let failure: (code: number) => void;
  const url = `${appEnvironment.apiBaseUrl}/users/7/location`;
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideHttpClient(withXhr()), provideHttpClientTesting()] });
    TestBed.inject(SessionService).setSession({ token: 't', refreshToken: 'r', userId: 7, role: 'USER' });
    vi.spyOn(TestBed.inject(GeolocationService), 'capture').mockImplementation((ok, bad) => { success = ok; failure = bad; });
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => { http.verify(); vi.restoreAllMocks(); });
  const open = () => { const f = TestBed.createComponent(LocationControlComponent); f.detectChanges(); return f; };
  const prepare = (c: LocationControlComponent, status = absent) => {
    c['capture'](); const get = http.expectOne(url); expect(get.request.method).toBe('GET');
    expect(TestBed.inject(GeolocationService).capture).not.toHaveBeenCalled();
    get.flush(status, { headers: { ETag: tag } });
  };
  it('does not acquire or fetch on load; GET revision precedes one-shot and confirmed save only', () => {
    const f = open(); const c = f.componentInstance;
    http.expectNone(url); expect(TestBed.inject(GeolocationService).capture).not.toHaveBeenCalled();
    prepare(c); success(point);
    const put = http.expectOne(url); expect(put.request.method).toBe('PUT');
    expect(put.request.headers.get('If-Match')).toBe(tag);
    expect(put.request.body).toEqual({ latitude: 12.345678, longitude: -76.543219, consent: true });
    expect(c['status']()?.available).toBe(false); put.flush(present); f.detectChanges();
    expect(c['status']()).toEqual(present); expect(c['busy']()).toBe(false);
    expect(f.nativeElement.textContent).toMatch(/Vigente hasta \d{2}\/\d{2}\/\d{4}, \d{2}:\d{2}/);
    expect(f.nativeElement.textContent).not.toContain(present.expiresAt);
    expect(f.nativeElement.textContent).not.toContain('12.345678');
    expect(localStorage.getItem('musicmatch.session')).not.toContain('latitude');
    expect(sessionStorage.length).toBe(0);
  });
  it.each([0,1,2,3])('sensor error %s keeps previous confirmed snapshot without saving', code => {
    const c = open().componentInstance; prepare(c, present); failure(code);
    http.expectNone(request => request.method === 'PUT'); expect(c['status']()).toEqual(present);
    expect(c['error']()).not.toBe(''); expect(c['busy']()).toBe(false);
  });
  it('load/status missing revision and unavailable server never trigger capture', () => {
    const c = open().componentInstance; c['load'](); http.expectOne(url).flush(absent);
    expect(c['status']()).toEqual(absent); expect(c['busy']()).toBe(false);
    c['capture'](); http.expectOne(url).flush(absent); expect(c['error']()).toContain('revisión');
    c['capture'](); http.expectOne(url).flush({}, { status:500, statusText:'Error' });
    expect(c['error']()).toContain('consultar'); expect(TestBed.inject(GeolocationService).capture).not.toHaveBeenCalled();
  });
  it.each([412,401,500])('PUT%s does not replay or recapture and preserves previous state', status => {
    const c = open().componentInstance; prepare(c,present); success(point);
    http.expectOne(url).flush({}, { status, statusText:'Error' });
    expect(c['status']()).toEqual(present); expect(c['error']()).not.toBe('');
    expect(TestBed.inject(GeolocationService).capture).toHaveBeenCalledTimes(1); http.expectNone(url);
  });
  it('revocation invalidates GPS before DELETE and confirms only after response', () => {
    const c=open().componentInstance; prepare(c,present); c['revoke']();
    const remove=http.expectOne(url); expect(remove.request.method).toBe('DELETE');
    success(point); http.expectNone(url); expect(c['status']()?.available).toBe(true);
    remove.flush(null); expect(c['status']()?.available).toBe(false); expect(c['statusText']()).toContain('eliminada');
    c['revoke'](); http.expectOne(url).flush({}, {status:500,statusText:'Error'});
    expect(c['error']()).toContain('confirmar');
  });
  for (const abandon of ['destroy','logout','swap'] as const) {
    it(`${abandon}: late GPS cannot send a first write`, () => {
      const f=open(); const c=f.componentInstance; prepare(c);
      if(abandon==='destroy') f.destroy(); else if(abandon==='logout') TestBed.inject(SessionService).clear();
      else TestBed.inject(SessionService).setSession({token:'other',refreshToken:'other',userId:8,role:'USER'});
      success(point); failure(1); http.expectNone(url);
      c['capture'](); c['revoke'](); http.expectNone(url);
    });
    it(`${abandon}: late HTTP cannot apply old state, even an uncancellable double`, () => {
      const f=open(); const c=f.componentInstance; const response=new Subject<HttpResponse<LocationStatus>>();
      vi.spyOn(TestBed.inject(LocationApiService),'put').mockReturnValue(response);
      prepare(c); success(point);
      if(abandon==='destroy') f.destroy(); else if(abandon==='logout') TestBed.inject(SessionService).clear();
      else TestBed.inject(SessionService).setSession({token:'other',refreshToken:'other',userId:8,role:'USER'});
      response.next(new HttpResponse({body:present,headers:new HttpHeaders({ETag:tag})}));
      expect(c['status']()?.available).not.toBe(true);
    });
  }
  it('rejects a nonfinite sensor double without PUT', () => {
    const c=open().componentInstance; prepare(c); success({coords:{latitude:NaN,longitude:0}} as GeolocationPosition);
    http.expectNone(url); expect(c['error']()).toContain('no válida');
  });
});

describe('Adaptador Geolocation one-shot', () => {
  afterEach(() => vi.unstubAllGlobals());
  it('uses fresh bounded acquisition, no watch/high accuracy', () => {
    const read=vi.fn(); const fail=vi.fn(); vi.stubGlobal('navigator',{geolocation:{getCurrentPosition:read}});
    new GeolocationService().capture(vi.fn(),fail);
    expect(read).toHaveBeenCalledWith(expect.any(Function),expect.any(Function),{maximumAge:0,timeout:10000,enableHighAccuracy:false});
    read.mock.calls[0][1]({code:3}); expect(fail).toHaveBeenCalledWith(3);
  });
  it('reports unsupported without acquisition', () => {
    vi.stubGlobal('navigator',{}); const fail=vi.fn(); new GeolocationService().capture(vi.fn(),fail); expect(fail).toHaveBeenCalledWith(0);
  });
});
