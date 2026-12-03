import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const token = auth.token;
  const headers: Record<string, string> = {};
  if (req.url.startsWith('/api/')) {
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }
    if (staffDevice(auth.user()?.role === 'ADMIN')) {
      headers['X-Ferraille-Staff'] = '1';
    }
  }
  const request = Object.keys(headers).length ? req.clone({ setHeaders: headers }) : req;
  return next(request).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401 && token) {
        auth.logout();
        router.navigate(['/connexion'], { queryParams: { retour: router.url } });
      }
      return throwError(() => error);
    }),
  );
};

function staffDevice(isAdmin: boolean): boolean {
  try {
    if (isAdmin) {
      localStorage.setItem('ferraille.staff', '1');
      return true;
    }
    return localStorage.getItem('ferraille.staff') === '1';
  } catch {
    return isAdmin;
  }
}
