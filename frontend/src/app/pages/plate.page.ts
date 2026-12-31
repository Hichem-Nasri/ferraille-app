import { ChangeDetectionStrategy, Component, Input, OnChanges, OnInit, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MAKES } from '../core/labels';
import { SITE_NAME, SeoService } from '../core/seo.service';
import { slugify } from '../core/slug';
import { BottomNavComponent } from '../shared/bottom-nav.component';
import { QuickRequestComponent } from '../shared/quick-request.component';

interface PlateEstimate {
  series: number;
  year: number | null;
  month: number | null;
  precise: boolean;
  label: string;
}

interface YearRange {
  year: number;
  from: number;
  to: number;
}

@Component({
  selector: 'fr-plate-page',
  standalone: true,
  imports: [FormsModule, RouterLink, BottomNavComponent, QuickRequestComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page wide">
      <nav class="crumbs small" aria-label="Fil d'Ariane"><a routerLink="/">Accueil</a> › <span>Année de la plaque</span></nav>
      <div class="stack head">
        <h1 class="h1">De quelle année est ma plaque تونس ?</h1>
        <p class="muted">Tape le nombre à <b>gauche</b> de « تونس » : on te dit quand la voiture a été immatriculée, et quelles pièces lui vont.</p>
        <p class="muted rtl">اكتب النومرو اللي على اليسار متاع « تونس » و اعرف كرهبتك من أنا عام</p>
      </div>

      <form class="card card-pad stack gap12" (ngSubmit)="search()">
        <div class="plate" aria-hidden="true">
          <span class="num">{{ seriesShown() }}</span><span class="tn">تونس</span><span class="num muted-num">····</span>
        </div>
        <label class="stack gap4">
          <span class="strong small">Série de la plaque</span>
          <input class="input big" name="q" inputmode="numeric" autocomplete="off" placeholder="ex. 245" [(ngModel)]="query" (ngModelChange)="typing()">
        </label>
        <button type="submit" class="btn btn-primary btn-block">Voir l'année</button>
      </form>

      @if (estimate(); as e) {
        <section class="card card-pad stack gap8 result">
          <span class="big-year">{{ e.year ?? '—' }}</span>
          <span class="strong">{{ e.label }}</span>
          @if (e.year) { <span class="muted small rtl">سيري {{ e.series }} تونس : كرهبة متاع {{ e.year }}</span> }
          @if (!e.precise) { <span class="muted small">Pour les séries d'avant 2017, les données publiques sont incomplètes : l'année peut varier d'un an.</span> }
        </section>

        <section class="stack gap8">
          <span class="strong">Trouve les pièces pour ta voiture{{ e.year ? ' de ' + e.year : '' }}</span>
          <div class="chips">
            @for (m of makes; track m) {
              <a class="chip" [routerLink]="['/pieces-auto', slug(m)]">{{ m }}</a>
            }
          </div>
        </section>

        <fr-quick-request [headline]="'ما لقيتش القطعة؟ حطّ طلبك'" subtitle="Indique ta voiture et l'année : les vendeurs qui ont la pièce te contactent. Gratuit, sans compte." />
      } @else if (error()) {
        <div class="error">{{ error() }}</div>
      }

      @if (table().length) {
        <section class="card card-pad stack gap8">
          <h2 class="h3">Séries de plaques par année</h2>
          @for (r of table(); track r.year) {
            <div class="row between line">
              <span class="strong">{{ r.year }}</span>
              <span>séries {{ r.from }}@if (r.to !== r.from) { à {{ r.to }} }</span>
            </div>
          }
          <span class="muted small">Estimation indicative, calculée à partir des séries publiées. Une série change tous les 9 999 véhicules.</span>
        </section>
      }
    </div>
    <fr-bottom-nav />
  `,
  styles: `
    .crumbs { color: var(--ink-3); display: flex; gap: 6px; }
    .head { gap: 6px; }
    .h1 { font-size: 26px; margin: 0; }
    .h3 { font-size: 17px; margin: 0; }
    .rtl { direction: rtl; text-align: right; }
    .gap4 { gap: 4px; } .gap8 { gap: 8px; } .gap12 { gap: 12px; }
    .strong { font-weight: 700; }
    .plate { display: flex; align-items: center; justify-content: center; gap: 14px; background: #111; color: #fff; border-radius: 10px; border: 3px solid #fff; outline: 2px solid #111; padding: 10px 18px; font-size: 34px; font-weight: 800; letter-spacing: 1px; }
    .plate .tn { font-size: 26px; }
    .plate .muted-num { opacity: .35; }
    .input.big { font-size: 22px; text-align: center; }
    .result { border: 2px solid var(--green); align-items: flex-start; }
    .big-year { font-size: 48px; font-weight: 900; color: var(--green); line-height: 1; }
    .chips { display: flex; flex-wrap: wrap; gap: 8px; }
    .line { padding: 4px 0; border-bottom: 1px solid var(--line-soft); font-size: 14px; }
  `,
})
export class PlatePage implements OnInit, OnChanges {
  private readonly http = inject(HttpClient);
  private readonly seo = inject(SeoService);
  private readonly router = inject(Router);

  @Input() serie?: string;

  query = '';
  readonly makes = MAKES.slice(0, 16);
  readonly estimate = signal<PlateEstimate | null>(null);
  readonly table = signal<YearRange[]>([]);
  readonly error = signal<string | null>(null);
  readonly seriesShown = signal('245');

  private started = false;

  ngOnInit(): void {
    if (!this.started) {
      this.ngOnChanges();
    }
  }

  ngOnChanges(): void {
    this.started = true;
    this.query = this.serie ?? '';
    this.typing();
    this.load(this.serie ?? '');
  }

  typing(): void {
    const m = this.query.match(/\d{2,3}/);
    this.seriesShown.set(m ? m[0] : '245');
  }

  search(): void {
    const m = this.query.match(/\d{2,3}/);
    if (!m) {
      this.error.set('Tape la série : le nombre de 2 ou 3 chiffres à gauche de « تونس ».');
      this.estimate.set(null);
      return;
    }
    void this.router.navigate(['/annee-plaque', m[0]]);
  }

  slug(make: string): string {
    return slugify(make);
  }

  private load(q: string): void {
    this.error.set(null);
    this.http.get<{ estimate: PlateEstimate | null; table: YearRange[] }>('/api/plaque', { params: q ? { q } : {} }).subscribe({
      next: (r) => {
        this.estimate.set(r.estimate);
        this.table.set(r.table);
        this.seo.set(r.estimate
          ? { title: `Plaque ${r.estimate.series} تونس : quelle année ? | ${SITE_NAME}`, description: r.estimate.label, path: `/annee-plaque/${r.estimate.series}` }
          : { title: `Plaque تونس : de quelle année est ma voiture ? | ${SITE_NAME}`, description: 'Tape la série de ta plaque tunisienne et découvre l’année d’immatriculation de ta voiture.', path: '/annee-plaque' });
      },
      error: () => this.error.set('Impossible de calculer pour le moment, réessaie dans un instant.'),
    });
  }
}
