import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { SessionService } from '../auth/session/session.service';

export const guestGuard: CanActivateFn = () => {
  const session = inject(SessionService);
  return session.isAuthenticated()
    ? inject(Router).createUrlTree([session.session()?.role === 'ADMIN' ? '/admin/reports' : '/onboarding'])
    : true;
};
