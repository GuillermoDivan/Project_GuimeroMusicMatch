import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';
import { SessionService } from '../auth/session.service';
import { SessionLifecycleService } from '../auth/session-lifecycle.service';
import { ChatMessage } from '../models/matching.models';
import { ChatRealtimeService } from './chat-realtime.service';

const instances = vi.hoisted(() => {
  // Angular comparte módulos entre specs: el componente puede haber cargado el cliente real.
  vi.resetModules();
  return [] as any[];
});
vi.mock('@stomp/stompjs', () => ({ Client: class {
  constructor() { instances.push(this); }
  connected = false;
  connectHeaders = {};
  activate = vi.fn();
  deactivate = vi.fn(() => Promise.resolve());
  publish = vi.fn();
  subscribe = vi.fn(() => ({ unsubscribe: vi.fn() }));
} }));

describe('ChatRealtimeService', () => {
  let service: ChatRealtimeService;
  let session: SessionService;
  const lifecycle = { credential: vi.fn() };
  const clients = () => instances;
  const message: ChatMessage = { messageId: 1, chatId: 10, authorId: 7, content: 'Hola', createdAt: '2026-10-20T10:00:00', deliveryStatus: 'SENT', deliveredAt: null, readAt: null };
  beforeEach(() => {
    localStorage.clear();
    vi.clearAllMocks();
    instances.length = 0;
    TestBed.configureTestingModule({ providers: [{ provide: SessionLifecycleService, useValue: lifecycle }] });
    session = TestBed.inject(SessionService);
    session.setSession({ token: 'old', refreshToken: 'r', userId: 3, role: 'USER' });
    lifecycle.credential.mockImplementation(() => of(session.token()));
    service = TestBed.inject(ChatRealtimeService);
  });
  const connected = async (client: any) => { await client.beforeConnect(); client.connected = true; client.onConnect(); };
  it('prepares every CONNECT with the current token, requests history0 and exposes reconnect state', async () => {
    service.connect(10);
    const client = clients()[0];
    await connected(client);
    expect(client.connectHeaders.Authorization).toBe('Bearer old');
    expect(client.publish).toHaveBeenCalledWith({ destination: '/app/history/10', body: '{"page":0,"size":30}' });
    expect(service.state()).toBe('connected');
    client.onWebSocketClose();
    expect(service.state()).toBe('reconnecting');
    session.rotate({ token: 'new', refreshToken: 'r2', userId: 3, role: 'USER' }, session.generation());
    await connected(client);
    expect(client.connectHeaders.Authorization).toBe('Bearer new');
  });
  it('drops offline A messages on exit and ignores all stale A callbacks in B / another account', async () => {
    service.connect(10);
    const old = clients()[0];
    service.send(10, 'never publish');
    service.disconnect();
    service.connect(20);
    const current = clients()[1];
    await connected(current);
    await connected(old);
    old.onStompError(); old.onWebSocketError(); old.onWebSocketClose();
    expect(service.state()).toBe('connected');
    expect(old.publish).not.toHaveBeenCalled();
    expect(current.publish.mock.calls.some(([call]: any) => call.destination.includes('/send'))).toBe(false);
    session.setSession({ token: 'other', refreshToken: 'r3', userId: 9, role: 'USER' });
    expect(service.state()).toBe('unavailable');
    service.send(20, 'ignored');
    expect(current.deactivate).toHaveBeenCalled();
  });
  it('terminates cancellation during credential preparation and broker errors', async () => {
    const pending = new Subject<string>();
    lifecycle.credential.mockReturnValue(pending);
    service.connect(10);
    const client = clients()[0];
    const preparing = client.beforeConnect();
    service.disconnect();
    pending.next('late'); pending.complete();
    await preparing;
    expect(client.connectHeaders).toEqual({});
    service.connect(20);
    const next = clients()[1];
    next.onStompError();
    expect(service.state()).toBe('unavailable');
  });
  it('stops reconnect when credential renewal fails and does not publish without a valid context', async () => {
    lifecycle.credential.mockReturnValue(throwError(() => new Error('expired')));
    const errors = vi.fn(); service.errors.subscribe(errors);
    service.connect(10); const client = clients()[0]; await client.beforeConnect();
    expect(client.deactivate).toHaveBeenCalled(); expect(service.state()).toBe('unavailable');
    service.send(10, 'ignored'); service.confirmDelivered(message);
    expect(client.publish).not.toHaveBeenCalled(); expect(errors).toHaveBeenCalledTimes(1);
  });
  it('ARI034-03 accepts queued sends during reconnect but explicitly rejects after terminal ERROR', async () => {
    service.connect(10); const client = clients()[0];
    expect(service.send(10, 'queued')).toBe(true);
    await connected(client);
    expect(client.publish).toHaveBeenCalledWith({ destination: '/app/send/10', body: '{"content":"queued"}' });
    client.onStompError(); const calls = client.publish.mock.calls.length;
    expect(service.send(10, 'rejected')).toBe(false);
    expect(client.publish).toHaveBeenCalledTimes(calls);
  });
  it('finishes circular delivered broadcasts, including duplicates, own and advanced states', async () => {
    service.connect(10);
    const client = clients()[0];
    await connected(client);
    service.messages.subscribe(item => service.confirmDelivered(item));
    const callback = client.subscribe.mock.calls[0][1];
    client.publish.mockImplementation((call: any) => {
      if (call.destination.includes('/delivered/')) callback({ body: JSON.stringify({ ...message, deliveryStatus: 'DELIVERED' }) });
    });
    for (const item of [message, message, { ...message, deliveryStatus: 'READ' }, { ...message, messageId: 2, authorId: 3 }]) callback({ body: JSON.stringify(item) });
    expect(client.publish.mock.calls.filter(([call]: any) => call.destination.includes('/delivered/'))).toHaveLength(1);
  });
  it('keeps pending sends within a reconnect, ignores other chat, parses frames and reports invalid frames', async () => {
    service.connect(10);
    const client = clients()[0];
    service.send(10, 'queued'); service.send(20, 'wrong');
    expect(service.requestHistory(10, 1, 30)).toBe(false);
    await connected(client);
    expect(client.publish).toHaveBeenCalledWith({ destination: '/app/send/10', body: '{"content":"queued"}' });
    const receive = vi.fn(); const history = vi.fn(); const errors = vi.fn();
    service.messages.subscribe(receive); service.histories.subscribe(history); service.errors.subscribe(errors);
    const [topic, queue] = client.subscribe.mock.calls.map((args: any) => args[1]);
    topic({ body: JSON.stringify(message) }); topic({ body: '{' });
    queue({ body: JSON.stringify({ content: [message], number: 0 }) }); queue({ body: '{' });
    expect(receive).toHaveBeenCalledWith(message);
    expect(history).toHaveBeenCalledTimes(1);
    expect(errors).toHaveBeenCalledTimes(2);
    service.disconnect(); topic({ body: JSON.stringify(message) });
    expect(receive).toHaveBeenCalledTimes(1);
    session.clear(); service.connect(10);
    expect(errors).toHaveBeenCalledTimes(3);
  });
});
