import { Injectable, computed, signal } from '@angular/core';
import { AuthSession } from '../../models/auth-session';
import { Subject } from 'rxjs';

const SESSION_KEY = 'musicmatch.session';

@Injectable({ providedIn: 'root' })
export class SessionService {
  private readonly sessionState = signal<AuthSession | null>(this.readSession());
  private readonly generationState = signal(0);
  readonly generation = this.generationState.asReadonly();
  readonly invalidated = new Subject<void>();

  readonly session = this.sessionState.asReadonly();
  readonly token = computed(() => this.sessionState()?.token ?? null);
  readonly refreshToken = computed(() => this.sessionState()?.refreshToken ?? null);
  readonly userId = computed(() => this.sessionState()?.userId ?? null);
  readonly isAuthenticated = computed(() => this.sessionState() !== null);

  setSession(session: AuthSession): void {
    this.store(session);
    this.generationState.update(value => value + 1);
    this.invalidated.next();
  }

  rotate(session: AuthSession, generation: number): boolean {
    if (generation !== this.generation() || session.userId !== this.userId() || session.role !== this.session()?.role) return false;
    this.store(session);
    return true;
  }

  private store(session: AuthSession): void {
    if (!session.token || !session.refreshToken || !Number.isInteger(session.userId) || session.userId <= 0 || !['USER', 'ADMIN'].includes(session.role)) {
      throw new Error('La sesión requiere tokens, userId y un rol válido.');
    }
    localStorage.setItem(SESSION_KEY, JSON.stringify(session));
    this.sessionState.set(session);
  }

  clear(): void {
    localStorage.removeItem(SESSION_KEY);
    this.sessionState.set(null);
    this.generationState.update(value => value + 1);
    this.invalidated.next();
  }

  private readSession(): AuthSession | null {
    const stored = localStorage.getItem(SESSION_KEY);
    if (!stored) return null;

    try {
      const session = JSON.parse(stored) as Partial<AuthSession>;
       return typeof session.token === 'string' && session.token.length > 0 &&
         typeof session.refreshToken === 'string' && session.refreshToken.length > 0 &&
         typeof session.userId === 'number' && Number.isInteger(session.userId) && session.userId > 0 &&
         (session.role === 'USER' || session.role === 'ADMIN')
         ? { token: session.token, refreshToken: session.refreshToken, userId: session.userId, role: session.role }
         : null;
    } catch {
       localStorage.removeItem(SESSION_KEY);
      return null;
    }
  }
}
