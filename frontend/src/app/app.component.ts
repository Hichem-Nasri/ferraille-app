import { watchSlowInteractions } from './core/slow-interactions';
import { HttpClient } from '@angular/common/http';
import { Component, DestroyRef, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRouteSnapshot, NavigationEnd, Router, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { AuthService } from './core/auth.service';
import { MetaPixelService } from './core/meta-pixel.service';
import { FollowUpComponent } from './shared/follow-up.component';
import { SITE_NAME, SeoService } from './core/seo.service';
import { TopNavComponent } from './shared/top-nav.component';
import { SiteFooterComponent } from './shared/site-footer.component';

@Component({
  selector: 'fr-root',
  standalone: true,
  imports: [RouterOutlet, TopNavComponent, FollowUpComponent, SiteFooterComponent],
  template: `<div class="app-shell"><fr-top-nav /><router-outlet /><fr-site-footer /><fr-follow-up /></div>`,
})
export class AppComponent {
  private readonly router = inject(Router);
  private readonly seo = inject(SeoService);
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly pixel = inject(MetaPixelService);
  private firstVisit = true;

  constructor() {
    watchSlowInteractions();
    this.pixel.start();
    this.router.events
      .pipe(
        filter((e): e is NavigationEnd => e instanceof NavigationEnd),
        takeUntilDestroyed(inject(DestroyRef)),
      )
      .subscribe((event) => {
        this.trackVisit(event.urlAfterRedirects);
        let route: ActivatedRouteSnapshot = this.router.routerState.snapshot.root;
        while (route.firstChild) {
          route = route.firstChild;
        }
        const title = route.data['title'] as string | undefined;
        if (title) {
          this.seo.set({ title: `${title} | ${SITE_NAME}`, description: route.data['description'] as string | undefined, noindex: route.data['noindex'] === true });
        }
      });
  }

  private trackVisit(url: string): void {
    const path = url.split(/[?#]/)[0];
    const params = new URLSearchParams(url.includes('?') ? url.split('?')[1].split('#')[0] : '');
    const src = params.get('src') ?? params.get('utm_source') ?? (this.firstVisit ? searchSource(document.referrer) : null);
    if (src && !(this.firstVisit && !params.get('src') && !params.get('utm_source') && sessionStorage.getItem('ferraille.src'))) {
      sessionStorage.setItem('ferraille.src', src);
    }
    if (this.auth.user()?.role === 'ADMIN') {
      localStorage.setItem('ferraille.noTrack', '1');
    }
    if (path.startsWith('/admin') || localStorage.getItem('ferraille.noTrack') === '1') {
      return;
    }
    const referrer = this.firstVisit ? document.referrer : '';
    this.firstVisit = false;
    const source = sessionStorage.getItem('ferraille.src') ?? undefined;
    this.pixel.pageView();
    this.http.post('/api/visits', { path, referrer, source }).subscribe({ error: () => undefined });
  }
}

function searchSource(referrer: string): string | null {
  let host = '';
  try {
    host = referrer ? new URL(referrer).hostname.toLowerCase() : '';
  } catch {
    return null;
  }
  if (/(^|\.)google\./.test(host)) {
    return 'google';
  }
  if (/(^|\.)bing\.com$/.test(host)) {
    return 'bing';
  }
  if (/(^|\.)(chatgpt\.com|openai\.com)$/.test(host)) {
    return 'chatgpt';
  }
  return null;
}
