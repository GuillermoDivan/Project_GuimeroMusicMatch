import { Injectable, inject } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, catchError, defer, finalize, map, of, shareReplay, throwError } from 'rxjs';
import { AuthApiService } from '../api/auth-api.service';
import { SessionService } from './session.service';

@Injectable({ providedIn: 'root' })
export class SessionLifecycleService {
  private readonly session = inject(SessionService);
  private readonly auth = inject(AuthApiService);
  private readonly router = inject(Router);
  private flight?: { generation: number; result: Observable<string> };

  recover(generation: number, rejectedToken: string | null): Observable<string> {
    return defer(() => {
      if (generation !== this.session.generation() || !this.session.session()) return throwError(() => new Error('Sesión abandonada.'));
      if (this.session.token() !== rejectedToken) return of(this.session.token()!);
      if (this.flight?.generation === generation) return this.flight.result;
      const refresh = this.session.refreshToken()!;
      const result = defer(() => this.auth.refresh(refresh)).pipe(
        map(value => {
          if (!this.session.rotate(value, generation)) throw new Error('Sesión abandonada.');
          return value.token;
        }),
        catchError(error => {
          if (generation === this.session.generation()) {
            this.session.clear();
            void this.router.navigate(['/auth/login']);
          }
          return throwError(() => error);
        }),
        finalize(() => { if (this.flight?.result === result) this.flight = undefined; }),
        shareReplay({ bufferSize: 1, refCount: false }),
      );
      this.flight = { generation, result };
      return result;
    });
  }

  credential(generation: number): Observable<string> {
    return defer(() => {
      const token = this.session.token();
      if (!token || generation !== this.session.generation()) return throwError(() => new Error('Sesión no disponible.'));
      let expires = 0;
      try { expires = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'))).exp; } catch { /* El servidor valida el JWT. */ }
      return expires && expires * 1000 <= Date.now() + 30000 ? this.recover(generation, token) : of(token);
    });
  }

  logout(): void {
    const refresh = this.session.refreshToken();
    this.session.clear();
    void this.router.navigate(['/auth/login']);
    if (refresh) this.auth.logout(refresh).subscribe({ error: () => undefined });
  }
}
