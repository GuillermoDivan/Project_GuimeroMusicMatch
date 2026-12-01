import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { SessionService } from '../auth/session/session.service';

export const userGuard: CanActivateFn = () => {
  const role = inject(SessionService).session()?.role;
  return role === 'USER' ? true : inject(Router).createUrlTree([role === 'ADMIN' ? '/admin/reports' : '/auth/login']);
};
