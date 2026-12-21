import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig } from '@angular/core';
import { NavigationError, provideRouter, withComponentInputBinding, withInMemoryScrolling, withNavigationErrorHandler } from '@angular/router';
import { routes } from './app.routes';
import { authInterceptor } from './core/auth.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideRouter(
      routes,
      withComponentInputBinding(), withInMemoryScrolling({ scrollPositionRestoration: 'top', anchorScrolling: 'enabled' }),
      withNavigationErrorHandler(reloadOnStaleChunk),
    ),
    provideHttpClient(withInterceptors([authInterceptor])),
  ],
};

function reloadOnStaleChunk(event: NavigationError): void {
  const message = String((event.error as { message?: string } | null)?.message ?? event.error ?? '');
  if (/Loading chunk|dynamically imported module|Failed to fetch|importing a module script failed|error loading/i.test(message)) {
    const key = 'ferraille.reloadedFor';
    try {
      if (sessionStorage.getItem(key) === event.url) {
        return;
      }
      sessionStorage.setItem(key, event.url);
    } catch {
      return;
    }
    window.location.assign(event.url);
  }
}
