import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AuthService } from './auth.service';

export interface PushGuest {
  publishToken?: string | null;
  dispatchToken?: string | null;
}

export type PushState = 'unsupported' | 'ios-install' | 'denied' | 'off' | 'on' | 'busy';

@Injectable({ providedIn: 'root' })
export class PushService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private guest: PushGuest | null = null;
  readonly state = signal<PushState>('off');

  setGuest(guest: PushGuest | null): void {
    this.guest = guest && (guest.publishToken || guest.dispatchToken) ? guest : null;
  }

  canSubscribe(): boolean {
    return this.auth.isLoggedIn() || this.guest !== null;
  }

  askPermission(): void {
    if (!this.supported() || Notification.permission !== 'default') {
      return;
    }
    try {
      void Notification.requestPermission();
    } catch {
      return;
    }
  }

  async enableIfAllowed(guest?: PushGuest | null): Promise<void> {
    if (guest) {
      this.setGuest(guest);
    }
    if (!this.supported() || !this.canSubscribe()) {
      return;
    }
    if (Notification.permission === 'default') {
      try {
        await Notification.requestPermission();
      } catch {
        return;
      }
    }
    if (Notification.permission === 'granted') {
      await this.enable();
    }
  }

  async refresh(): Promise<void> {
    if (!this.supported()) {
      this.state.set(this.isIos() && !this.isStandalone() ? 'ios-install' : 'unsupported');
      return;
    }
    if (Notification.permission === 'denied') {
      this.state.set('denied');
      return;
    }
    try {
      const reg = await navigator.serviceWorker.getRegistration('/');
      const sub = await reg?.pushManager.getSubscription();
      if (sub && Notification.permission === 'granted' && this.canSubscribe()) {
        await this.register(sub.endpoint);
        this.state.set('on');
        return;
      }
    } catch {
      this.state.set('off');
      return;
    }
    this.state.set('off');
  }

  async enable(): Promise<void> {
    if (!this.supported()) {
      await this.refresh();
      return;
    }
    this.state.set('busy');
    try {
      const permission = await Notification.requestPermission();
      if (permission !== 'granted') {
        this.state.set(permission === 'denied' ? 'denied' : 'off');
        return;
      }
      const reg = await navigator.serviceWorker.register('/push-sw.js', { scope: '/' });
      await navigator.serviceWorker.ready;
      const { key } = await firstValueFrom(this.http.get<{ key: string }>('/api/push/key'));
      const sub =
        (await reg.pushManager.getSubscription()) ??
        (await reg.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: toBytes(key) }));
      await this.register(sub.endpoint);
      this.state.set('on');
    } catch {
      this.state.set('off');
    }
  }

  async disable(): Promise<void> {
    try {
      const reg = await navigator.serviceWorker.getRegistration('/');
      const sub = await reg?.pushManager.getSubscription();
      if (sub) {
        await firstValueFrom(this.http.post('/api/push/unsubscribe', { endpoint: sub.endpoint }));
        await sub.unsubscribe();
      }
    } finally {
      this.state.set('off');
    }
  }

  private async register(endpoint: string): Promise<void> {
    if (this.auth.isLoggedIn()) {
      await firstValueFrom(this.http.post('/api/push/subscribe', { endpoint }));
      return;
    }
    if (this.guest) {
      await firstValueFrom(this.http.post('/api/push/subscribe-guest', {
        endpoint,
        publishToken: this.guest.publishToken ?? null,
        dispatchToken: this.guest.dispatchToken ?? null,
      }));
      return;
    }
    throw new Error('no owner');
  }

  private supported(): boolean {
    return typeof window !== 'undefined' && 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window;
  }

  private isIos(): boolean {
    return /iphone|ipad|ipod/i.test(navigator.userAgent);
  }

  private isStandalone(): boolean {
    return window.matchMedia?.('(display-mode: standalone)').matches || (navigator as Navigator & { standalone?: boolean }).standalone === true;
  }
}

function toBytes(base64url: string): Uint8Array {
  const padded = (base64url + '='.repeat((4 - (base64url.length % 4)) % 4)).replace(/-/g, '+').replace(/_/g, '/');
  const raw = atob(padded);
  const out = new Uint8Array(raw.length);
  for (let i = 0; i < raw.length; i++) {
    out[i] = raw.charCodeAt(i);
  }
  return out;
}
