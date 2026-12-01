import { provideHttpClient, withXhr } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { BehaviorSubject, Subject } from 'rxjs';
import { signal } from '@angular/core';
import { ChatRealtimeService } from '../../../core/api/chat/chat-realtime.service';
import { SessionService } from '../../../core/auth/session/session.service';
import { appEnvironment } from '../../../core/config/app-environment';
import { ChatMessage } from '../../../core/models/chat-message';
import { MessagePage } from '../../../core/models/message-page';
import { chat, history, message } from '../../../core/models/integration-fixtures.spec-helper';
import { ChatDetailComponent } from './chat-detail.component';

describe('ChatDetailComponent integración reconciliación/lectura/history', () => {
  let http: HttpTestingController;
  let realtime: { state: ReturnType<typeof signal>; messages: Subject<ChatMessage>; histories: Subject<MessagePage>; errors: Subject<string>; connect: ReturnType<typeof vi.fn>; disconnect: ReturnType<typeof vi.fn>; send: ReturnType<typeof vi.fn>; confirmDelivered: ReturnType<typeof vi.fn> };
  const base = appEnvironment.apiBaseUrl;
  let params: BehaviorSubject<Map<string, string>>;
  beforeEach(() => {
    localStorage.clear();
    params = new BehaviorSubject(new Map([['id', '10']]));
    realtime = { state: signal('connected'), messages: new Subject(), histories: new Subject(), errors: new Subject(), connect: vi.fn(), disconnect: vi.fn(), send: vi.fn(() => true), confirmDelivered: vi.fn() };
    TestBed.configureTestingModule({ providers: [provideHttpClient(withXhr()), provideHttpClientTesting(), provideRouter([]), { provide: ActivatedRoute, useValue: { snapshot: { paramMap: params.value }, paramMap: params } }, { provide: ChatRealtimeService, useValue: realtime }] });
    TestBed.inject(SessionService).setSession({ token: 'jwt', refreshToken: 'r', userId: 7, role: 'USER' });
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => { http.verify(); vi.restoreAllMocks(); });
  const open = (content: ChatMessage[] = []) => {
    const fixture = TestBed.createComponent(ChatDetailComponent); fixture.detectChanges();
    http.expectOne(`${base}/chats/10`).flush(chat());
    http.expectOne(`${base}/chats/10/messages?page=0&size=30`).flush(history(content, 0, 31));
    if (content.some(item => item.authorId !== 7 && !item.readAt)) http.expectOne(`${base}/chats/10/read`).flush(null);
    return fixture;
  };
  it('keeps unique IDs and monotonic states; duplicate echo never consumes another repeated-text optimistic send', () => {
    const fixture = open(); const component = fixture.componentInstance;
    component['draft'] = 'repetido'; component['send'](); component['draft'] = 'repetido'; component['send']();
    expect(new Set(component['messages']().map(item => item.messageId)).size).toBe(2);
    const first = { ...message(31, 7), content: 'repetido' };
    realtime.messages.next(first); realtime.messages.next(first);
    expect(component['messages']()).toHaveLength(2);
    expect(component['messages']().filter(item => item.pending)).toHaveLength(1);
    realtime.messages.next({ ...first, deliveryStatus: 'DELIVERED', deliveredAt: '2026-10-20T10:01:00' });
    realtime.messages.next(first);
    realtime.messages.next({ ...first, messageId: 32 });
    realtime.messages.next({ ...first, deliveryStatus: 'READ', readAt: '2026-10-20T10:02:00' });
    expect(component['messages']()).toHaveLength(2);
    expect(component['messages']().find(item => item.messageId === 31)?.deliveryStatus).toBe('READ');
    expect(component['messages']().some(item => item.pending)).toBe(false);
    expect(component['statusLabel']({ ...first, failed: true })).toBe('no enviado');
    expect(component['statusLabel']({ ...first, pending: true })).toBe('enviando');
    expect(component['statusLabel']({ ...first, deliveryStatus: 'READ' })).toBe('leído');
    expect(component['statusLabel']({ ...first, deliveryStatus: 'DELIVERED' })).toBe('entregado');
    expect(component['statusLabel'](first)).toBe('enviado');
  });
  it('reads new incoming messages, handles arrivals during pending PATCH, exposes retry and never invents READ broadcast', () => {
    const fixture = open([message()]); const component = fixture.componentInstance;
    realtime.messages.next(message(2)); const firstRead = http.expectOne(`${base}/chats/10/read`);
    expect(firstRead.request.method).toBe('PATCH'); expect(firstRead.request.body).toBeNull();
    realtime.messages.next(message(3)); firstRead.flush(null);
    http.expectOne(`${base}/chats/10/read`).flush('fallo', { status: 500, statusText: 'Error' }); fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Reintentar lectura');
    expect(component['messages']().find(item => item.messageId === 2)?.deliveryStatus).toBe('SENT');
    component['retryRead'](); http.expectOne(`${base}/chats/10/read`).flush(null);
    realtime.messages.next(message(3)); http.expectNone(`${base}/chats/10/read`);
    expect(component['readError']()).toBe('');
  });
  it('does not trigger the chat-wide PATCH while tab is hidden and retries on visibility', () => {
    const fixture = open();
    const hidden = vi.spyOn(document, 'hidden', 'get').mockReturnValue(true);
    realtime.messages.next(message(2)); http.expectNone(`${base}/chats/10/read`);
    hidden.mockReturnValue(false); document.dispatchEvent(new Event('visibilitychange'));
    http.expectOne(`${base}/chats/10/read`).flush(null);
    expect(fixture.componentInstance['messages']()).toHaveLength(1);
  });
  it('merges history0 gaps/reconnect, retries older page after failure offline without skipping and preserves chronology', () => {
    const fixture = open(Array.from({ length: 30 }, (_, i) => message(i + 2, 7))); const component = fixture.componentInstance;
    realtime.histories.next(history([message(32, 7)], 0, 32));
    realtime.histories.next(history([message(32, 7), message(33, 7)], 0, 33));
    expect(component['messages']()).toHaveLength(32);
    component['loadOlder'](); http.expectOne(`${base}/chats/10/messages?page=1&size=30`).flush('offline', { status: 500, statusText: 'Error' });
    expect(component['historyLoading']()).toBe(false);
    component['loadOlder'](); realtime.errors.next('STOMP desconectado, REST sigue disponible');
    http.expectOne(`${base}/chats/10/messages?page=1&size=30`).flush(history([message(1, 7)], 1, 33));
    expect(component['messages']().map(item => item.messageId)).toEqual(Array.from({ length: 33 }, (_, i) => i + 1));
    expect(component['hasOlder']()).toBe(false);
    realtime.histories.next(history([message(33, 7)], 0, 33));
    expect(component['hasOlder']()).toBe(false);
    component['loadOlder'](); http.expectNone(`${base}/chats/10/messages?page=2&size=30`);
  });
  for (const recoveryFirst of [true, false]) {
    it.each([true, false])('ARI034-02 history0/REST1 interleaving recoveryFirst=' + recoveryFirst + ', last=%s', last => {
      const fixture = open([message(40, 7)]); const component = fixture.componentInstance;
      component['loadOlder'](); const older = http.expectOne(`${base}/chats/10/messages?page=1&size=30`);
      const recovery = () => realtime.histories.next(history([message(41, 7)], 0, 61));
      if (recoveryFirst) {
        recovery(); expect(component['historyLoading']()).toBe(true);
        component['loadOlder'](); http.expectNone(`${base}/chats/10/messages?page=1&size=30`);
      }
      older.flush(history([message(10, 7)], 1, last ? 60 : 61));
      if (!recoveryFirst) recovery();
      expect(component['historyLoading']()).toBe(false); expect(component['hasOlder']()).toBe(!last);
      expect(component['messages']().map(item => item.messageId)).toEqual([10, 40, 41]);
      component['loadOlder'](); http.expectNone(`${base}/chats/10/messages?page=1&size=30`);
      if (last) http.expectNone(`${base}/chats/10/messages?page=2&size=30`);
      else http.expectOne(`${base}/chats/10/messages?page=2&size=30`).flush(history([message(1, 7)], 2, 61));
    });
  }
  it.each(['terminal', 'initial-history-failure'])('ARI034-03 rejects send after %s without losing draft or creating pending bubbles', failure => {
    let fixture;
    if (failure === 'terminal') {
      fixture = open(); realtime.errors.next('Error STOMP terminal');
    } else {
      fixture = TestBed.createComponent(ChatDetailComponent); fixture.detectChanges();
      http.expectOne(`${base}/chats/10`).flush(chat());
      http.expectOne(`${base}/chats/10/messages?page=0&size=30`).flush({}, { status: 500, statusText: 'Error' });
      expect(realtime.connect).not.toHaveBeenCalled();
    }
    realtime.state.set('unavailable'); realtime.send.mockReturnValue(false);
    const component = fixture.componentInstance; component['draft'] = 'Conservar borrador'; component['send']();
    expect(component['draft']).toBe('Conservar borrador'); expect(component['messages']()).toEqual([]);
    expect(component['errorMessage']()).toContain('no está disponible');
    // Reconexión recuperable del mismo contexto sí acepta/enfila el envío.
    realtime.state.set('reconnecting'); realtime.send.mockReturnValue(true); component['send']();
    expect(component['draft']).toBe(''); expect(component['messages']()).toHaveLength(1);
  });
  it('ignores old chat frames and cancels pending REST on route/context change or logout', () => {
    const fixture = open(); const component = fixture.componentInstance;
    const nextParams = new Map([['id', '20']]);
    const route = TestBed.inject(ActivatedRoute) as unknown as { snapshot: { paramMap: Map<string, string> } };
    route.snapshot.paramMap = nextParams; params.next(nextParams);
    const pending = http.expectOne(`${base}/chats/20`);
    realtime.messages.next(message()); expect(component['messages']()).toEqual([]);
    TestBed.inject(SessionService).clear(); expect(pending.cancelled).toBe(true);
    realtime.messages.next({ ...message(), chatId: 20 }); expect(component['messages']()).toEqual([]);
    fixture.destroy(); expect(realtime.disconnect).toHaveBeenCalled();
  });
  it('reports and blocks with visible errors, ignores empty actions', () => {
    const fixture = open(); const component = fixture.componentInstance;
    vi.spyOn(window, 'prompt').mockReturnValueOnce(null).mockReturnValue('motivo');
    component['report'](message()); component['report'](message());
    http.expectOne(`${base}/reported-messages`).flush('fallo', { status: 500, statusText: 'Error' });
    component['report'](message()); http.expectOne(`${base}/reported-messages`).flush({});
    expect(component['errorMessage']()).toContain('Reporte enviado');
    vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValue(true);
    component['block'](); component['block'](); http.expectOne(`${base}/users/7/ban/10`).flush('fallo', { status: 403, statusText: 'Forbidden' });
    expect(component['errorMessage']()).toContain('No pudimos bloquear');
    component['draft'] = ' '; component['send'](); expect(realtime.send).not.toHaveBeenCalled();
    realtime.errors.next('Canal caído'); expect(component['errorMessage']()).toBe('Canal caído');
  });
});
