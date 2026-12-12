import { ChangeDetectionStrategy, Component, Input, computed, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DinarPipe } from '../core/dinar.pipe';
import { categoryMeta } from '../core/labels';
import { ListingSummary } from '../core/models';
import { PartIconComponent } from './part-icon.component';
import { TranslatePipe } from '../core/i18n';
import { PhotoDirective } from './photo.directive';

@Component({
  selector: 'fr-listing-card',
  standalone: true,
  imports: [PhotoDirective, RouterLink, DinarPipe, PartIconComponent, TranslatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <a class="card listing" [routerLink]="['/piece', listing.id, listing.slug]">
      <div class="thumb" [style.background]="meta().tint" [style.color]="meta().tone">
        @if (listing.coverPhoto) {
          <img [frPhoto]="listing.coverPhoto" [alt]="alt()" loading="lazy" decoding="async" width="200" height="128">
        } @else {
          <fr-part-icon [name]="meta().icon" [size]="64" />
        }
        <span class="badges">
          @if (listing.featured) { <span class="badge star">★ {{ 'À la une' | t }}</span> }
          @if (listing.sellerType === 'PRO') { <span class="badge">PRO</span> }
          @if (listing.sellerVerified) { <span class="badge ok">✓ {{ 'Vérifiée' | t }}</span> }
        </span>
      </div>
      <div class="body">
        <span class="row top-line">
          <span class="price">{{ listing.price | dinar }}</span>
          @if (listing.views >= 10) { <span class="views">👁 {{ listing.views }}</span> }
        </span>
        <h3 class="title">{{ listing.title }}</h3>
        <span class="meta">{{ subtitle() }}</span>
      </div>
    </a>
  `,
  styles: `
    .listing { display: flex; flex-direction: column; overflow: hidden; color: var(--ink); font-weight: 400; }
    .top-line { justify-content: space-between; gap: 6px; }
    .views { display: inline-flex; align-items: center; gap: 3px; font-size: 12px; color: var(--muted); font-weight: 600; }
    .thumb { height: 128px; position: relative; display: flex; align-items: center; justify-content: center; }
    .thumb img { width: 100%; height: 100%; object-fit: cover; }
    .badges { position: absolute; top: 10px; inset-inline-start: 10px; display: flex; gap: 4px; flex-wrap: wrap; }
    .badge.star { background: var(--lime); color: var(--forest); }
    .badge.ok { background: var(--white); color: var(--green); }
    .body { padding: 12px; display: flex; flex-direction: column; gap: 4px; }
    .price { font-size: 18px; }
    .title { margin: 0; font-family: var(--font); letter-spacing: 0; font-size: 13px; font-weight: 600; line-height: 1.3; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
    .meta { font-size: 12px; color: var(--muted); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  `,
})
export class ListingCardComponent {
  private readonly data = signal<ListingSummary | null>(null);

  @Input({ required: true })
  set listing(value: ListingSummary) {
    this.data.set(value);
  }
  get listing(): ListingSummary {
    return this.data()!;
  }

  readonly meta = computed(() => categoryMeta(this.data()!.category));
  readonly alt = computed(() => `${this.data()!.title} d'occasion`);
  readonly subtitle = computed(() => {
    const l = this.data()!;
    return [l.fitsLabel, l.city].filter(Boolean).join(' · ');
  });
}
