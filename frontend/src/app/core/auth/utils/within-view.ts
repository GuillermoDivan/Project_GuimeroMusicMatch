import { DestroyRef } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EMPTY, MonoTypeOperatorFunction, defer, takeUntil } from 'rxjs';
import { SessionService } from '../session/session.service';

/** Captura la sesión de la vista, no la que exista al iniciar una petición tardía. */
export function withinView(session: SessionService, destroyRef: DestroyRef): <T>() => MonoTypeOperatorFunction<T> {
  const generation = session.generation();
  return <T>() => source => defer(() => destroyRef.destroyed || generation !== session.generation()
    ? EMPTY
    : source.pipe(takeUntil(session.invalidated), takeUntilDestroyed(destroyRef)));
}
