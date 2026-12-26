import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

export const customerShopGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.getRole() === 'ROLE_ADMIN' ? router.createUrlTree(['/admin/dashboard']) : true;
};
