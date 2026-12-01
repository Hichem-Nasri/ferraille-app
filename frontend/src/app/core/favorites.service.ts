import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, map, tap } from 'rxjs';
import { ApiService } from './api.service';

const IDS_KEY = 'ferraille.favorites';
const CLIENT_KEY = 'ferraille.favKey';

@Injectable({ providedIn: 'root' })
export class FavoritesService {
  private readonly api = inject(ApiService);
  readonly ids = signal<number[]>(this.read());
  readonly count = computed(() => this.ids().length);

  has(id: number): boolean {
    return this.ids().includes(id);
  }

  toggle(id: number): Observable<boolean> {
    const adding = !this.has(id);
    const call = adding ? this.api.favorite(id, this.clientKey()) : this.api.unfavorite(id, this.clientKey());
    this.save(adding ? [id, ...this.ids()] : this.ids().filter((x) => x !== id));
    return call.pipe(
      tap({ error: () => this.save(adding ? this.ids().filter((x) => x !== id) : [id, ...this.ids()]) }),
      map(() => adding),
    );
  }

  forget(id: number): void {
    this.save(this.ids().filter((x) => x !== id));
  }

  private clientKey(): string {
    try {
      let key = localStorage.getItem(CLIENT_KEY);
      if (!key) {
        key = typeof crypto !== 'undefined' && 'randomUUID' in crypto
          ? crypto.randomUUID()
          : `${Date.now().toString(36)}-${Math.random().toString(36).slice(2)}-${Math.random().toString(36).slice(2)}`;
        localStorage.setItem(CLIENT_KEY, key);
      }
      return key;
    } catch {
      return `${Date.now().toString(36)}-${Math.random().toString(36).slice(2)}-${Math.random().toString(36).slice(2)}`;
    }
  }

  private read(): number[] {
    try {
      const raw = JSON.parse(localStorage.getItem(IDS_KEY) || '[]');
      return Array.isArray(raw) ? raw.filter((x) => typeof x === 'number') : [];
    } catch {
      return [];
    }
  }

  private save(ids: number[]): void {
    const unique = [...new Set(ids)].slice(0, 60);
    this.ids.set(unique);
    try {
      localStorage.setItem(IDS_KEY, JSON.stringify(unique));
    } catch {
      return;
    }
  }
}
