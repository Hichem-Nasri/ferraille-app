import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { followedRequests } from '../core/my-requests';

interface Item {
  token: string | null;
  title: string;
  status?: 'OPEN' | 'CLOSED';
  createdAt?: string;
}

@Component({
  selector: 'fr-my-requests-page',
  standalone: true,
  imports: [RouterLink, DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page narrow stack gap16">
      <h1 class="h1">📌 Mes demandes</h1>
      <span class="muted">Clique sur une demande pour voir les vendeurs qui ont ta pièce et les contacter.</span>
      @for (r of items(); track r.token ?? r.title) {
        @if (r.token) {
          <a class="card card-pad row between item" [routerLink]="['/ma-demande', r.token]">
            <span class="stack">
              <span class="strong">{{ r.title }}</span>
              <span class="muted small">
                @if (r.createdAt) { {{ r.createdAt | date: 'd MMM' }} · }
                {{ r.status === 'CLOSED' ? 'Fermée' : 'En cours' }}
              </span>
            </span>
            <span class="link">Voir →</span>
          </a>
        }
      } @empty {
        <div class="card card-pad stack gap8">
          <span class="muted">Aucune demande pour l'instant.</span>
          <a routerLink="/demandes" class="btn btn-primary">Je cherche une pièce</a>
        </div>
      }
    </div>
  `,
  styles: [`.item { text-decoration: none; color: inherit; gap: 12px; }`],
})
export class MyRequestsPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);
  readonly items = signal<Item[]>(followedRequests().map((f) => ({ token: f.token, title: f.title, status: 'OPEN' })));

  ngOnInit(): void {
    if (!this.auth.isLoggedIn()) {
      return;
    }
    this.api.myRequests().subscribe({
      next: (page) => {
        const server: Item[] = page.content.map((r) => ({
          token: r.followToken ?? null,
          title: `${r.description} · ${r.make} ${r.model}`,
          status: r.status,
          createdAt: r.createdAt,
        }));
        const known = new Set(server.map((s) => s.token));
        this.items.set([...server, ...this.items().filter((l) => !known.has(l.token))]);
      },
      error: () => undefined,
    });
  }
}
