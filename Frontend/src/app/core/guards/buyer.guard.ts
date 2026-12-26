import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

export const buyerGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const role = auth.getRole();
  if (role === 'ROLE_CUSTOMER') return true;
  if (role) return router.parseUrl(auth.homeForRole(role));
  return router.createUrlTree(['/login'], { queryParams: { returnTo: state.url } });
};
