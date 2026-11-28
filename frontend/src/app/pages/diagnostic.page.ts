import { ChangeDetectionStrategy, Component, Input, OnInit, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { SYMPTOMS, Symptom, SuspectPart, symptomBySlug } from '../core/diagnostic';
import { shrinkImage } from '../core/image-resize';
import { categoryMeta } from '../core/labels';
import { ListingSummary, PartIdentification } from '../core/models';
import { SITE_NAME, SeoService } from '../core/seo.service';
import { BottomNavComponent } from '../shared/bottom-nav.component';
import { ListingCardComponent } from '../shared/listing-card.component';

@Component({
  selector: 'fr-diagnostic-page',
  standalone: true,
  imports: [RouterLink, ListingCardComponent, BottomNavComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page wide">
      @if (symptom(); as s) {
        <a routerLink="/diagnostic" class="small back">← Tous les symptômes</a>
        <div class="stack head">
          <span class="emoji">{{ s.icon }}</span>
          <h1 class="h1">{{ s.title }}</h1>
          <p class="lead">{{ s.explanation }}</p>
          @if (s.urgent) { <div class="card card-pad warn">⚠️ {{ s.advice }}</div> } @else { <div class="card card-pad tip">💡 {{ s.advice }}</div> }
        </div>

        <h2 class="section-title">Pièces probablement en cause</h2>
        <div class="parts">
          @for (p of s.parts; track p.name) {
            <div class="card card-pad stack part">
              <strong>{{ p.name }}</strong>
              <span class="muted small">{{ p.why }}</span>
              <div class="row gap">
                <a class="btn btn-primary grow" [routerLink]="['/pieces', slugOf(p)]" [queryParams]="{ q: p.query }">Voir les {{ p.name.toLowerCase() }}s d’occasion</a>
                <a class="btn btn-ghost" routerLink="/demandes" [queryParams]="{ piece: p.name, cat: p.category }">Demander</a>
              </div>
            </div>
          }
        </div>

        @if (results().length) {
          <h2 class="section-title">Disponible en ce moment</h2>
          <div class="grid-cards">
            @for (l of results(); track l.id) { <fr-listing-card [listing]="l" /> }
          </div>
        }
        <p class="muted small disclaimer">Ces indications sont générales. Seul un mécanicien peut confirmer la panne après avoir examiné votre voiture.</p>
      } @else {
        <div class="stack head">
          <h1 class="h1">Diagnostic : quelle pièce changer ?</h1>
          <p class="lead">Choisissez ce que fait votre voiture. On vous dit quelles pièces sont souvent en cause, et où les trouver d’occasion en Tunisie.</p>
        </div>

        @if (aiEnabled()) {
          <label class="card card-pad identify">
            <input type="file" accept="image/*" hidden (change)="identify($event)">
            <span class="emoji">📷</span>
            <span class="stack">
              <strong>{{ identifying() ? 'Analyse de la photo…' : 'Vous avez la pièce en main ? Prenez-la en photo' }}</strong>
              <span class="muted small">On reconnaît la pièce et on vous montre les mêmes en vente.</span>
            </span>
          </label>
          @if (identifyError()) { <div class="error">{{ identifyError() }}</div> }
          @if (identified(); as r) {
            <div class="card card-pad stack found">
              <strong>Pièce reconnue : {{ r.part }}</strong>
              @if (r.make || r.model) { <span class="small">Véhicule probable : {{ r.make }} {{ r.model }}</span> }
              @if (r.note) { <span class="muted small">{{ r.note }}</span> }
              <div class="row gap">
                <a class="btn btn-primary grow" [routerLink]="['/pieces', catSlug(r.category)]" [queryParams]="{ q: r.query }">Voir les pièces en vente</a>
                <a class="btn btn-ghost" routerLink="/demandes" [queryParams]="{ piece: r.part, cat: r.category }">Demander</a>
              </div>
            </div>
          }
        }

        <div class="symptoms">
          @for (s of symptoms; track s.slug) {
            <a class="card card-pad sym" [routerLink]="['/diagnostic', s.slug]">
              <span class="emoji">{{ s.icon }}</span>
              <span class="stack">
                <strong>{{ s.title }}</strong>
                <span class="muted small">{{ s.summary }}</span>
              </span>
            </a>
          }
        </div>
      }
    </div>
    <fr-bottom-nav />
  `,
  styles: `
    .head { gap: 10px; margin-bottom: 18px; }
    .h1 { font-size: 28px; margin: 0; line-height: 1.15; }
    .lead { margin: 0; font-size: 16px; line-height: 1.55; color: var(--ink-2); max-width: 760px; }
    .emoji { font-size: 34px; line-height: 1; }
    .back { display: inline-block; margin-bottom: 10px; }
    .warn { background: #fff4e5; }
    .tip { background: #f2f8ec; }
    .parts { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 12px; margin-bottom: 18px; }
    .part { gap: 8px; }
    .gap { gap: 8px; flex-wrap: wrap; }
    .grid-cards { display: grid; grid-template-columns: repeat(auto-fill, minmax(170px, 1fr)); gap: 12px; }
    .symptoms { display: grid; grid-template-columns: repeat(auto-fill, minmax(300px, 1fr)); gap: 12px; }
    .sym { display: flex; gap: 14px; align-items: flex-start; text-decoration: none; color: inherit; }
    .sym .stack { gap: 4px; }
    .identify { display: flex; gap: 14px; align-items: center; cursor: pointer; border: 2px dashed #9fb3a6; margin-bottom: 14px; }
    .found { gap: 6px; margin-bottom: 14px; background: #f2f8ec; }
    .disclaimer { margin-top: 18px; }
  `,
})
export class DiagnosticPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);
  private readonly seo = inject(SeoService);
  private readonly router = inject(Router);
  private initialized = false;

  readonly symptoms = SYMPTOMS;
  readonly symptom = signal<Symptom | null>(null);
  readonly results = signal<ListingSummary[]>([]);
  readonly aiEnabled = signal(false);
  readonly identifying = signal(false);
  readonly identified = signal<PartIdentification | null>(null);
  readonly identifyError = signal<string | null>(null);

  @Input()
  set slug(value: string | undefined) {
    const s = symptomBySlug(value) ?? null;
    if (value && !s) {
      this.router.navigateByUrl('/diagnostic');
    }
    this.symptom.set(s);
    if (this.initialized) {
      this.refresh();
    }
  }

  ngOnInit(): void {
    this.initialized = true;
    this.auth.config().subscribe({ next: (c) => this.aiEnabled.set(!!c.aiEnabled), error: () => undefined });
    this.refresh();
  }

  slugOf(p: SuspectPart): string {
    return categoryMeta(p.category).slug;
  }

  catSlug(c: string): string {
    return categoryMeta(c as never).slug;
  }

  async identify(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) {
      return;
    }
    this.identifying.set(true);
    this.identifyError.set(null);
    this.identified.set(null);
    const small = await shrinkImage(file);
    this.api.identify(small).subscribe({
      next: (r) => {
        this.identifying.set(false);
        this.identified.set(r);
      },
      error: (e) => {
        this.identifying.set(false);
        this.identifyError.set(errorMessage(e));
      },
    });
  }

  private refresh(): void {
    const s = this.symptom();
    this.results.set([]);
    if (s) {
      this.seo.set({
        title: `${s.title} : causes et pièces à changer | ${SITE_NAME}`,
        description: `${s.summary} ${s.parts.map((p) => p.name).join(', ')} : les pièces souvent en cause, et où les trouver d’occasion en Tunisie.`,
        path: `/diagnostic/${s.slug}`,
      });
      const first = s.parts[0];
      this.api.searchListings({ q: first.query, page: 0, size: 8 }).subscribe({
        next: (p) => this.results.set(p.content.slice(0, 8)),
        error: () => undefined,
      });
    } else {
      this.seo.set({
        title: `Diagnostic auto : quelle pièce changer selon le symptôme ? | ${SITE_NAME}`,
        description: 'Votre voiture patine, chauffe, ne démarre pas ou fait du bruit ? Trouvez les pièces souvent en cause et achetez-les d’occasion en Tunisie.',
        path: '/diagnostic',
      });
    }
  }
}
