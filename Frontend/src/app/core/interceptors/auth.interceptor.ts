import { HttpBackend, HttpClient, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { switchMap } from 'rxjs';
import { environment } from '../../../environments/environment';

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith(environment.apiUrl + '/')) return next(request);

  const authenticated = request.clone({ withCredentials: true });
  if (['GET', 'HEAD', 'OPTIONS'].includes(request.method) || request.headers.has('X-CSRF-TOKEN')) {
    return next(authenticated);
  }

  const http = new HttpClient(inject(HttpBackend));
  return http.get<{ headerName: string; token: string }>(environment.apiUrl + '/auth/csrf', { withCredentials: true })
    .pipe(switchMap(csrf => next(authenticated.clone({ setHeaders: { [csrf.headerName]: csrf.token } }))));
};
