import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { FavoritesService } from '../core/favorites.service';
import { ListingSummary } from '../core/models';
import { BottomNavComponent } from '../shared/bottom-nav.component';
import { ListingCardComponent } from '../shared/listing-card.component';

@Component({
  selector: 'fr-favorites-page',
  standalone: true,
  imports: [RouterLink, ListingCardComponent, BottomNavComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page wide">
      <div class="stack">
        <h1 class="h1">❤️ Mes favoris</h1>
        <span class="muted">Les pièces que tu as gardées de côté. Le vendeur sait que sa pièce t'intéresse.</span>
      </div>
      @if (loading()) {
        <div class="empty">Chargement…</div>
      } @else if (listings().length === 0) {
        <div class="empty card">Aucun favori pour l'instant. Touche le ❤️ sur une pièce pour la garder ici.<br><a routerLink="/">Voir les pièces</a></div>
      } @else {
        <div class="grid">
          @for (l of listings(); track l.id) {
            <fr-listing-card [listing]="l" />
          }
        </div>
      }
    </div>
    <fr-bottom-nav />
  `,
  styles: `
    .page { display: flex; flex-direction: column; gap: 18px; padding-bottom: 110px; }
    .h1 { font-size: 26px; margin: 0; }
    .grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
    @media (min-width: 900px) { .grid { grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 20px; } }
  `,
})
export class FavoritesPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly favorites = inject(FavoritesService);
  readonly listings = signal<ListingSummary[]>([]);
  readonly loading = signal(true);

  ngOnInit(): void {
    const ids = this.favorites.ids();
    if (ids.length === 0) {
      this.loading.set(false);
      return;
    }
    this.api.listingsByIds(ids).subscribe({
      next: (list) => {
        this.listings.set(list);
        ids.filter((id) => !list.some((l) => l.id === id)).forEach((id) => this.favorites.forget(id));
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }
}
