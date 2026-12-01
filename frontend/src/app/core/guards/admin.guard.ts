import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { SessionService } from '../auth/session/session.service';

export const adminGuard = () => {
  const session = inject(SessionService);
  const router = inject(Router);
  return session.session()?.role === 'ADMIN' ? true : router.createUrlTree(['/matches']);
};
