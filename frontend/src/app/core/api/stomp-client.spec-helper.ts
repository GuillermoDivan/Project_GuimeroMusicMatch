export class StompClientMock {
  static instances: StompClientMock[] = [];
  constructor() { StompClientMock.instances.push(this); }
  connected = false;
  connectHeaders = {};
  activate = vi.fn();
  deactivate = vi.fn(() => Promise.resolve());
  publish = vi.fn();
  subscribe = vi.fn(() => ({ unsubscribe: vi.fn() }));
}
