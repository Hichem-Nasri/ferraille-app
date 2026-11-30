import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export type PushState = 'unsupported' | 'ios-install' | 'denied' | 'off' | 'on' | 'busy';

@Injectable({ providedIn: 'root' })
export class PushService {
  private readonly http = inject(HttpClient);
  readonly state = signal<PushState>('off');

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
      if (sub && Notification.permission === 'granted') {
        await firstValueFrom(this.http.post('/api/push/subscribe', { endpoint: sub.endpoint }));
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
      await firstValueFrom(this.http.post('/api/push/subscribe', { endpoint: sub.endpoint }));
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
