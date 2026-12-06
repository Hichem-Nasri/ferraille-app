import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

export type FollowUpAnswer = 'BOUGHT' | 'ANSWERED' | 'NO_ANSWER';

export interface FollowUp {
  key: string;
  listingId?: number;
  sellerId?: number;
  requestId?: number;
  title: string;
  seller: string;
  channel: string;
  at: number;
  done?: boolean;
}

const STORE_KEY = 'ferraille.followUps';
const DELAY_MS = 3 * 60 * 60 * 1000;
const MAX_AGE_MS = 14 * 24 * 60 * 60 * 1000;

@Injectable({ providedIn: 'root' })
export class FollowUpService {
  private readonly http = inject(HttpClient);

  remember(entry: Omit<FollowUp, 'key' | 'at' | 'done'>): void {
    const key = entry.listingId ? `l${entry.listingId}` : `s${entry.sellerId}-r${entry.requestId ?? 0}`;
    const all = this.read().filter((f) => f.key !== key || f.done);
    if (all.some((f) => f.key === key && f.done)) {
      return;
    }
    all.push({ ...entry, key, at: Date.now() });
    this.write(all.slice(-20));
  }

  due(): FollowUp | null {
    const now = Date.now();
    return this.read().find((f) => !f.done && now - f.at >= DELAY_MS && now - f.at <= MAX_AGE_MS) ?? null;
  }

  answer(entry: FollowUp, answer: FollowUpAnswer): void {
    let source: string | null = null;
    try {
      source = sessionStorage.getItem('ferraille.src');
    } catch {
      source = null;
    }
    this.http
      .post<void>('/api/feedback', {
        listingId: entry.listingId ?? null,
        sellerId: entry.sellerId ?? null,
        requestId: entry.requestId ?? null,
        answer,
        channel: entry.channel,
        source,
      })
      .subscribe({ error: () => undefined });
    this.close(entry);
  }

  close(entry: FollowUp): void {
    this.write(this.read().map((f) => (f.key === entry.key ? { ...f, done: true } : f)));
  }

  private read(): FollowUp[] {
    try {
      const raw = JSON.parse(localStorage.getItem(STORE_KEY) ?? '[]');
      return Array.isArray(raw) ? raw : [];
    } catch {
      return [];
    }
  }

  private write(list: FollowUp[]): void {
    try {
      localStorage.setItem(STORE_KEY, JSON.stringify(list));
    } catch {
      return;
    }
  }
}
