import { QuickRequestComponent } from '../shared/quick-request.component';
import { ChangeDetectionStrategy, Component, Input, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { categoryMeta } from '../core/labels';
import { ListingSummary, VehicleEntry } from '../core/models';
import { SITE_NAME, SeoService } from '../core/seo.service';
import { BottomNavComponent } from '../shared/bottom-nav.component';
import { ListingCardComponent } from '../shared/listing-card.component';
import { ShareComponent } from '../shared/share.component';

@Component({
  selector: 'fr-vehicle-page',
  standalone: true,
  imports: [RouterLink, ListingCardComponent, BottomNavComponent, ShareComponent, QuickRequestComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page wide">
      <nav class="crumbs small" aria-label="Fil d'Ariane">
        <a routerLink="/">Accueil</a> ›
        @if (entry(); as e) {
          @if (e.model) { <a [routerLink]="['/pieces-auto', e.makeSlug]">{{ e.make }}</a> › <span>{{ e.model }}</span> }
          @else { <span>{{ e.make }}</span> }
        }
      </nav>
      @if (entry(); as e) {
        <div class="stack">
          <h1 class="h1">Pièces {{ label() }} d'occasion</h1>
          <span class="muted">{{ total() }} pièce{{ total() > 1 ? 's' : '' }} en ligne · contact direct avec le vendeur</span>
        </div>

        @if (related().length) {
          <div class="chips">
            @for (r of related(); track r.modelSlug) {
              <a class="chip" [routerLink]="['/pieces-auto', r.makeSlug, r.modelSlug]">{{ r.model }} <span class="muted">{{ r.count }}</span></a>
            }
          </div>
        }

        @if (thin()) {
          <div class="thin">
            <fr-quick-request [presetMake]="e.make" [presetModel]="e.model ?? null"
                              [headline]="'\u2067ما لقيتش القطعة متاع ' + label() + '؟ حطّ طلبك\u2069'"
                              [subtitle]="(total() === 0 ? 'Pas encore de pièce en ligne' : 'Seulement ' + total() + ' pièce' + (total() > 1 ? 's' : '') + ' en ligne') + ' pour ta ' + label() + ' : demande la tienne, les casses qui l’ont te contactent. Gratuit, sans compte.'" />
          </div>
        } @else {
          <fr-quick-request [presetMake]="e.make" [presetModel]="e.model ?? null"
                            [headline]="'Tu cherches une pièce pour ta ' + label() + ' ?'"
                            subtitle="Demande-la aux casses : ceux qui l'ont te répondent, et on te prévient dès qu'elle est publiée. Gratuit." />
        }

        @if (listings().length === 0 && !loading()) {
          <div class="empty card">Aucune pièce en ligne pour le moment.</div>
        } @else {
          <div class="listing-grid">
            @for (l of listings(); track l.id) { <fr-listing-card [listing]="l" /> }
          </div>
          @if (hasMore()) {
            <button type="button" class="btn btn-ghost btn-block" (click)="more()" [disabled]="loading()">Voir plus</button>
          }
        }

        @if (!thin()) {
        <div class="after-list">
          <fr-quick-request [presetMake]="e.make" [presetModel]="e.model ?? null"
                            [headline]="'\u2067ما لقيتش القطعة متاع ' + label() + '؟ حطّ طلبك\u2069'"
                            subtitle="⁧البيّاعة اللي عندهم القطعة يكلموك مباشرة، بلاش و بلا حساب⁩ · Gratuit, sans compte." />
        </div>
        }

        @if (priceRanges().length) {
          <section class="card card-pad stack gap8">
            <h2 class="h3">Prix des pièces {{ label() }} d'occasion</h2>
            @for (r of priceRanges(); track r.label) {
              <div class="row between price-row">
                <span>{{ r.label }} <span class="muted small">({{ r.count }})</span></span>
                <span class="strong">{{ r.text }}</span>
              </div>
            }
            <span class="muted small">Prix demandés par les vendeurs sur Ferraille, à négocier directement avec eux.</span>
          </section>
        }

        <section class="card card-pad stack helper">
          <span class="strong">Suivre les nouvelles pièces {{ label() }}</span>
          <button type="button" class="btn btn-ghost" (click)="alert(e)" [disabled]="alertBusy()">Créer une alerte {{ label() }}</button>
          @if (alertMessage()) { <span class="small ok">{{ alertMessage() }}</span> }
        </section>

        <section class="stack gap8">
          <span class="strong small">Partager cette page</span>
          <fr-share [url]="path()" [text]="'Pièces ' + label() + ' d’occasion en Tunisie 🔧'" src="modele" />
        </section>
      } @else if (notFound()) {
        <div class="empty card">Aucune pièce pour ce véhicule pour le moment.<br><a routerLink="/">Voir toutes les pièces</a></div>
      } @else {
        <div class="empty">Chargement…</div>
      }
      @if (error()) { <div class="error">{{ error() }}</div> }
    </div>
    <fr-bottom-nav />
  `,
  styles: `
    .crumbs { color: var(--ink-3); display: flex; gap: 6px; flex-wrap: wrap; }
    .h1 { font-size: 26px; margin: 0; }
    .chips { display: flex; gap: 8px; overflow-x: auto; scrollbar-width: none; padding-bottom: 4px; }
    .chips .chip { flex-shrink: 0; gap: 6px; }
    @media (min-width: 900px) { .chips { flex-wrap: wrap; overflow: visible; } }
    .helper { gap: 8px; }
    .actions { gap: 8px; flex-wrap: wrap; }
    .strong { font-weight: 700; }
    .ok { color: var(--green); font-weight: 600; }
    .gap8 { gap: 8px; }
    .h3 { font-size: 17px; margin: 0; }
    .thin { border-radius: 16px; box-shadow: 0 0 0 2px var(--lime); }
    .price-row { gap: 8px; font-size: 14px; padding: 4px 0; border-bottom: 1px solid var(--line-soft); }
  `,
})
export class VehiclePage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly seo = inject(SeoService);
  private readonly auth = inject(AuthService);

  private makeSlug = '';
  private modelSlug: string | null = null;
  private initialized = false;

  readonly all = signal<VehicleEntry[]>([]);
  readonly entry = signal<VehicleEntry | null>(null);
  readonly notFound = signal(false);
  readonly listings = signal<ListingSummary[]>([]);
  readonly total = signal(0);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly alertBusy = signal(false);
  readonly alertMessage = signal<string | null>(null);
  private readonly page = signal(0);
  private readonly totalPages = signal(0);
  readonly hasMore = computed(() => this.page() + 1 < this.totalPages());
  readonly thin = computed(() => !this.loading() && this.total() < 5);
  readonly priceRanges = computed(() => {
    const groups = new Map<string, number[]>();
    for (const l of this.listings()) {
      if (l.price && Number(l.price) > 0) {
        const list = groups.get(l.category) ?? [];
        list.push(Number(l.price));
        groups.set(l.category, list);
      }
    }
    return [...groups.entries()]
      .map(([c, prices]) => {
        const min = Math.round(Math.min(...prices));
        const max = Math.round(Math.max(...prices));
        return { label: categoryMeta(c as ListingSummary['category']).label, count: prices.length, text: min === max ? `${min} DT` : `de ${min} à ${max} DT` };
      })
      .sort((a, b) => b.count - a.count);
  });
  readonly label = computed(() => {
    const e = this.entry();
    return e ? (e.model ? `${e.make} ${e.model}` : e.make) : '';
  });
  readonly path = computed(() => {
    const e = this.entry();
    return e ? `/pieces-auto/${e.makeSlug}${e.modelSlug ? '/' + e.modelSlug : ''}` : '/';
  });
  readonly related = computed(() => {
    const e = this.entry();
    return e ? this.all().filter((v) => v.makeSlug === e.makeSlug && v.modelSlug && v.modelSlug !== e.modelSlug).slice(0, 30) : [];
  });

  @Input()
  set marque(value: string) {
    this.makeSlug = value;
    if (this.initialized) {
      this.resolve();
    }
  }

  @Input()
  set modele(value: string | undefined) {
    this.modelSlug = value ?? null;
    if (this.initialized) {
      this.resolve();
    }
  }

  ngOnInit(): void {
    this.initialized = true;
    this.api.vehicles().subscribe({
      next: (list) => {
        this.all.set(list);
        this.resolve();
      },
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  private resolve(): void {
    const e = this.all().find((v) => v.makeSlug === this.makeSlug && (v.modelSlug ?? null) === this.modelSlug) ?? null;
    this.entry.set(e);
    this.notFound.set(!e && this.all().length > 0);
    this.alertMessage.set(null);
    if (!e) {
      return;
    }
    const label = e.model ? `${e.make} ${e.model}` : e.make;
    this.seo.set({
      title: `Pièces ${label} d'occasion en Tunisie | ${SITE_NAME}`,
      description: `Pièces détachées ${label} d'occasion à vendre en Tunisie : ${e.count} annonce(s) de casses et de particuliers. Contact direct sur WhatsApp.`,
      path: this.path(),
    });
    this.load(0);
  }

  more(): void {
    this.load(this.page() + 1);
  }

  private load(page: number): void {
    const e = this.entry();
    if (!e) {
      return;
    }
    this.loading.set(true);
    this.api.searchListings({ make: e.make, model: e.model ?? undefined, page, size: 24 }).subscribe({
      next: (p) => {
        this.listings.set(page === 0 ? p.content : [...this.listings(), ...p.content]);
        this.total.set(p.totalElements);
        this.page.set(p.page);
        this.totalPages.set(p.totalPages);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(errorMessage(err));
        this.loading.set(false);
      },
    });
  }

  alert(e: VehicleEntry): void {
    if (!this.auth.isLoggedIn()) {
      this.alertMessage.set('Connecte-toi pour créer une alerte.');
      return;
    }
    this.alertBusy.set(true);
    this.api.createAlert({ make: e.make, model: e.model ?? undefined }).subscribe({
      next: () => {
        this.alertBusy.set(false);
        this.alertMessage.set('Alerte créée. Tu verras les nouvelles pièces dans « Alertes ».');
      },
      error: (err) => {
        this.alertBusy.set(false);
        this.alertMessage.set(errorMessage(err));
      },
    });
  }
}
