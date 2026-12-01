import { DestroyRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Observable, Subject, of } from 'rxjs';
import { SessionService } from '../session/session.service';
import { withinView } from './within-view';

describe('withinView política de vista y sesión', () => {
  beforeEach(() => { localStorage.clear(); TestBed.configureTestingModule({}); });
  it('cancela al invalidar y no suscribe nuevas operaciones de aquella vista', () => {
    const session = TestBed.inject(SessionService);
    session.setSession({ token: 'a', refreshToken: 'r', userId: 7, role: 'USER' });
    const destroy = TestBed.inject(DestroyRef);
    const scope = withinView(session, destroy);
    const pending = new Subject<number>(); const next = vi.fn();
    pending.pipe(scope()).subscribe(next);
    expect(pending.observed).toBe(true);
    session.clear(); expect(pending.observed).toBe(false);
    session.setSession({ token: 'b', refreshToken: 's', userId: 9, role: 'USER' });
    pending.next(42);
    const subscribe = vi.fn(); new Observable(subscribe).pipe(scope()).subscribe(next);
    expect(subscribe).not.toHaveBeenCalled(); expect(next).not.toHaveBeenCalled();
  });
  it('renovación conserva la vista, destrucción cancela y evita inicios tardíos', () => {
    const session = TestBed.inject(SessionService);
    const account = { token: 'a', refreshToken: 'r', userId: 7, role: 'USER' as const };
    session.setSession(account);
    const destroy = TestBed.inject(DestroyRef);
    const scope = withinView(session, destroy);
    const pending = new Subject<number>(); const next = vi.fn();
    pending.pipe(scope()).subscribe(next);
    session.rotate({ ...account, token: 'new' }, session.generation());
    pending.next(1); expect(next).toHaveBeenCalledExactlyOnceWith(1);
    TestBed.resetTestingModule();
    expect(pending.observed).toBe(false);
    of(2).pipe(scope()).subscribe(next);
    expect(next).toHaveBeenCalledTimes(1);
  });
});
