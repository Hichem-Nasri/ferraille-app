import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

type Fbq = ((...args: unknown[]) => void) & { callMethod?: (...a: unknown[]) => void; queue: unknown[]; push: unknown; loaded: boolean; version: string };

declare global {
  interface Window {
    fbq?: Fbq;
    _fbq?: Fbq;
  }
}

@Injectable({ providedIn: 'root' })
export class MetaPixelService {
  private readonly http = inject(HttpClient);
  private active = false;
  private started = false;

  start(): void {
    if (this.started || this.excluded()) {
      return;
    }
    this.started = true;
    this.http.get<{ metaPixelId?: string | null }>('/api/settings').subscribe({
      next: (s) => {
        if (s.metaPixelId && /^[0-9]{10,20}$/.test(s.metaPixelId)) {
          this.load(s.metaPixelId);
        }
      },
      error: () => undefined,
    });
  }

  pageView(): void {
    this.send('track', 'PageView');
  }

  viewContent(id: number, title: string, price: number | null): void {
    this.send('track', 'ViewContent', {
      content_ids: [String(id)],
      content_name: title,
      content_type: 'product',
      ...(price ? { value: price, currency: 'TND' } : {}),
    });
  }

  contact(channel: string, listing?: { id: number; title: string; price: number | null }): void {
    const data = {
      content_category: channel,
      ...(listing
        ? {
            content_ids: [String(listing.id)],
            content_name: listing.title,
            content_type: 'product',
            ...(listing.price ? { value: listing.price, currency: 'TND' } : {}),
          }
        : {}),
    };
    this.send('track', 'Contact', data);
    this.send('trackCustom', 'ContactVendeur', data);
  }

  registration(): void {
    try {
      if (localStorage.getItem('ferraille.pixelRegistered')) {
        return;
      }
      localStorage.setItem('ferraille.pixelRegistered', '1');
    } catch {
      return;
    }
    this.send('track', 'CompleteRegistration', { content_name: 'vendeur' });
  }

  lead(make: string): void {
    this.send('track', 'Lead', { content_category: make });
  }

  private send(...args: unknown[]): void {
    if (!this.active || this.excluded() || !window.fbq) {
      return;
    }
    window.fbq(...args);
  }

  private excluded(): boolean {
    try {
      return localStorage.getItem('ferraille.noTrack') === '1' || localStorage.getItem('ferraille.staff') === '1';
    } catch {
      return false;
    }
  }

  private load(id: string): void {
    if (!window.fbq) {
      const fbq = function (...args: unknown[]) {
        if (fbq.callMethod) {
          fbq.callMethod(...args);
        } else {
          fbq.queue.push(args);
        }
      } as Fbq;
      fbq.push = fbq;
      fbq.loaded = true;
      fbq.version = '2.0';
      fbq.queue = [];
      window.fbq = fbq;
      window._fbq = fbq;
      const script = document.createElement('script');
      script.async = true;
      script.src = 'https://connect.facebook.net/en_US/fbevents.js';
      document.head.appendChild(script);
    }
    window.fbq('set', 'autoConfig', false, id);
    window.fbq('init', id);
    this.active = true;
    this.pageView();
  }
}
