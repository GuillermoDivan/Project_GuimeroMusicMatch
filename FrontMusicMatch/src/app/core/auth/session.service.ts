import { Injectable, computed, signal } from '@angular/core';
import { AuthSession } from '../models/auth.models';

const SESSION_KEY = 'musicmatch.session';

@Injectable({ providedIn: 'root' })
export class SessionService {
  private readonly sessionState = signal<AuthSession | null>(this.readSession());

  readonly session = this.sessionState.asReadonly();
  readonly token = computed(() => this.sessionState()?.token ?? null);
  readonly userId = computed(() => this.sessionState()?.userId ?? null);
  readonly isAuthenticated = computed(() => this.sessionState() !== null);

  setSession(session: AuthSession): void {
    if (!session.token || !Number.isInteger(session.userId) || session.userId <= 0) {
      throw new Error('La sesión requiere token y userId.');
    }
    sessionStorage.setItem(SESSION_KEY, JSON.stringify(session));
    this.sessionState.set(session);
  }

  clear(): void {
    sessionStorage.removeItem(SESSION_KEY);
    this.sessionState.set(null);
  }

  private readSession(): AuthSession | null {
    const stored = sessionStorage.getItem(SESSION_KEY);
    if (!stored) return null;

    try {
      const session = JSON.parse(stored) as Partial<AuthSession>;
      return typeof session.token === 'string' && session.token.length > 0 &&
        typeof session.userId === 'number' && Number.isInteger(session.userId) && session.userId > 0
        ? { token: session.token, userId: session.userId }
        : null;
    } catch {
      sessionStorage.removeItem(SESSION_KEY);
      return null;
    }
  }
}
