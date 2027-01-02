import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

type Fbq = ((...args: unknown[]) => void) & { callMethod?: (...a: unknown[]) => void; queue: unknown[]; push: unknown; loaded: boolean; version: string };

declare global {
  interface Window {
    fbq?: Fbq;
    _fbq?: Fbq;
    dataLayer?: unknown[];
    gtag?: (...args: unknown[]) => void;
  }
}

@Injectable({ providedIn: 'root' })
export class MetaPixelService {
  private readonly http = inject(HttpClient);
  private active = false;
  private gaActive = false;
  private started = false;

  start(): void {
    if (this.started || this.excluded()) {
      return;
    }
    this.started = true;
    this.http.get<{ metaPixelId?: string | null; ga4Id?: string | null }>('/api/settings').subscribe({
      next: (s) => {
        if (s.ga4Id && /^G-[A-Z0-9]{6,14}$/.test(s.ga4Id)) {
          this.loadGa4(s.ga4Id);
        }
        if (s.metaPixelId && /^[0-9]{10,20}$/.test(s.metaPixelId)) {
          this.load(s.metaPixelId);
        }
      },
      error: () => undefined,
    });
  }

  pageView(): void {
    this.send('track', 'PageView');
    this.ga('page_view', { page_location: location.href, page_path: location.pathname, page_title: document.title });
  }

  viewContent(id: number, title: string, price: number | null): void {
    this.ga('view_item', { currency: 'TND', value: price ?? undefined, items: [{ item_id: String(id), item_name: title, price: price ?? undefined }] });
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
    this.ga('contact_vendeur', { method: channel, item_id: listing ? String(listing.id) : undefined, item_name: listing?.title });
  }

  orderStart(listing: { id: number; title: string; price: number | null }): void {
    this.send('track', 'AddToCart', {
      content_ids: [String(listing.id)],
      content_name: listing.title,
      content_type: 'product',
      ...(listing.price ? { value: listing.price, currency: 'TND' } : {}),
    });
    this.ga('add_to_cart', { currency: 'TND', value: listing.price ?? undefined, items: [{ item_id: String(listing.id), item_name: listing.title, price: listing.price ?? undefined }] });
  }

  order(listing: { id: number; title: string; price: number | null }, mode: string, token: string): void {
    const data = {
      content_ids: [String(listing.id)],
      content_name: listing.title,
      content_type: 'product',
      content_category: mode,
      num_items: 1,
      value: listing.price ?? 0,
      currency: 'TND',
    };
    this.send('track', 'Purchase', data, { eventID: `commande-${token}` });
    this.send('trackCustom', 'Commande', data);
    this.ga('purchase', { transaction_id: token, currency: 'TND', value: listing.price ?? 0, items: [{ item_id: String(listing.id), item_name: listing.title, price: listing.price ?? undefined, item_variant: mode }] });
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
    this.ga('sign_up', { method: 'vendeur' });
  }

  lead(make: string): void {
    this.send('track', 'Lead', { content_category: make });
    this.ga('generate_lead', { item_category: make });
  }

  private send(...args: unknown[]): void {
    if (!this.active || this.excluded() || !window.fbq) {
      return;
    }
    window.fbq(...args);
  }

  private ga(event: string, params: Record<string, unknown>): void {
    if (!this.gaActive || this.excluded() || !window.gtag) {
      return;
    }
    window.gtag('event', event, params);
  }

  private loadGa4(id: string): void {
    window.dataLayer = window.dataLayer || [];
    window.gtag = function (...args: unknown[]) {
      window.dataLayer!.push(args);
    };
    const script = document.createElement('script');
    script.async = true;
    script.src = `https://www.googletagmanager.com/gtag/js?id=${id}`;
    document.head.appendChild(script);
    window.gtag('js', new Date());
    const src = this.source();
    window.gtag('config', id, {
      send_page_view: false,
      ...(src ? { campaign_source: src, campaign_medium: src.startsWith('fb') || src.startsWith('ferraille') ? 'social' : src.startsWith('qr') ? 'qr' : 'referral', campaign_name: src } : {}),
    });
    this.gaActive = true;
    this.ga('page_view', { page_location: location.href, page_path: location.pathname, page_title: document.title });
  }

  private source(): string | null {
    try {
      const src = sessionStorage.getItem('ferraille.src');
      return src && !['google', 'bing'].includes(src) ? src.slice(0, 40) : null;
    } catch {
      return null;
    }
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
