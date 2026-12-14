import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

export const sellerGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const role = auth.getRole();
  return role === 'ROLE_SELLER' || role === 'ROLE_ADMIN'
    ? true
    : router.createUrlTree(['/login']);
};
