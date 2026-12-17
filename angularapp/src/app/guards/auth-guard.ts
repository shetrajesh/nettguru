
import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';
import { catchError, map, of } from 'rxjs';

export const authGuard: CanActivateFn = (route) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  const requiredRole = route.data?.['role'] as string | undefined;

  return authService.getCurrentUser().pipe(
    map((user) => {
      const actualRole = user.role
        .toUpperCase()
        .replace(/^ROLE_/, '');

      // Redirect users to their own dashboard
      // if they attempt to access another role's dashboard.
      if (requiredRole && actualRole !== requiredRole) {
        switch (actualRole) {
          case 'ADMIN':
            return router.createUrlTree(['/admin/dashboard']);

          case 'TEAM':
            return router.createUrlTree(['/team/dashboard']);

          case 'ASSOCIATE':
            return router.createUrlTree(['/associate/dashboard']);

          case 'REVIEWER':
            return router.createUrlTree(['/reviewer/dashboard']);

          case 'CLIENT':
            return router.createUrlTree(['/client/dashboard']);

          default:
            return router.createUrlTree(['/admin-login']);
        }
      }

      return true;
    }),

    catchError(() =>
      of(router.createUrlTree(['/admin-login']))
    )
  );
};
