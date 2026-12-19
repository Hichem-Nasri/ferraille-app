import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { followedRequests } from '../core/my-requests';

@Component({
  selector: 'fr-my-requests-page',
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page narrow stack gap16">
      <h1 class="h1">📌 Mes demandes</h1>
      @for (r of requests; track r.token) {
        <a class="card card-pad row between item" [routerLink]="['/ma-demande', r.token]">
          <span class="strong">{{ r.title }}</span>
          <span class="link">Voir →</span>
        </a>
      } @empty {
        <div class="card card-pad stack gap8">
          <span class="muted">Aucune demande sur ce téléphone pour l'instant.</span>
          <a routerLink="/demandes" class="btn btn-primary">Je cherche une pièce</a>
        </div>
      }
    </div>
  `,
  styles: [`.item { text-decoration: none; color: inherit; gap: 12px; }`],
})
export class MyRequestsPage {
  readonly requests = followedRequests();
}
