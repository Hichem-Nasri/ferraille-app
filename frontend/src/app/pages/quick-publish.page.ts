import { YesNoComponent } from '../shared/yes-no.component';
import { ChangeDetectionStrategy, Component, Input, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { shrinkImage } from '../core/image-resize';
import { CONDITIONS, MAKES } from '../core/labels';
import { Category, PartCondition, QuickSeller } from '../core/models';
import { PART_PRESETS, modelsFor, parseListingText, partPreset } from '../core/quick-parse';

@Component({
  selector: 'fr-quick-publish-page',
  standalone: true,
  imports: [YesNoComponent, FormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page quick">
      @if (loadError()) {
        <div class="card card-pad stack">
          <h1 class="h1">Lien invalide</h1>
          <span class="muted">Ce lien de publication n'existe pas ou a été désactivé. Demande un nouveau lien à l'équipe Ferraille.</span>
          <a routerLink="/" class="btn btn-primary">Aller sur Ferraille</a>
        </div>
      }
      @if (seller(); as s) {
        <div class="stack head">
          <span class="brand"><span class="mark">F</span>Ferraille</span>
          <h1 class="h1">Publier une pièce</h1>
          <span class="muted">Pour <strong>{{ s.sellerName }}</strong>{{ s.city ? ' · ' + s.city : '' }} · {{ s.activeListings }} pièce(s) en ligne. Gratuit, sans commission.</span>
        </div>

        @if (done()) {
          <div class="card card-pad stack ok">
            <span class="big">✅ Pièce publiée !</span>
            <span>Les acheteurs vous contacteront directement sur WhatsApp.</span>
            <div class="row gap">
              <button type="button" class="btn btn-primary grow" (click)="another()">Publier une autre pièce</button>
              <a class="btn btn-ghost" [href]="'/piece/' + done()" target="_blank" rel="noopener">Voir</a>
            </div>
          </div>
        } @else {
          <form class="stack gap16" (ngSubmit)="publish()">
            <label class="photo-zone card" [class.has]="photos().length">
              <input type="file" accept="image/*" multiple (change)="onFiles($event)" hidden>
              @if (photos().length) {
                <div class="thumbs">
                  @for (p of photos(); track p) { <img [src]="p" alt="Photo de la pièce"> }
                  <span class="add">+ Photo</span>
                </div>
              } @else {
                <span class="cam">📷</span>
                <strong>{{ uploading() ? 'Envoi des photos…' : 'Prendre ou choisir des photos' }}</strong>
                <span class="muted small">Jusqu'à 8 photos</span>
              }
            </label>
            @if (uploading() && photos().length) { <span class="muted small">Envoi des photos…</span> }

            @if (s.aiEnabled && firstFile) {
              <button type="button" class="btn btn-outline" (click)="identify()" [disabled]="identifying()">
                {{ identifying() ? 'Analyse de la photo…' : '✨ Remplir automatiquement avec la photo' }}
              </button>
            }
            @if (aiNote()) { <div class="card card-pad note small">{{ aiNote() }}</div> }

            <details class="paste card card-pad" [open]="pasteOpen()">
              <summary (click)="pasteOpen.set(!pasteOpen()); $event.preventDefault()">📋 Coller le texte de votre annonce WhatsApp ou Facebook</summary>
              <textarea class="input" rows="3" [(ngModel)]="pasteText" name="paste" placeholder="Ex. : Boîte de vitesse Golf 4 1.9 TDI 450 DT"></textarea>
              <button type="button" class="btn btn-ghost" (click)="applyPaste()">Remplir</button>
            </details>

            <div class="field">
              <label>Quelle pièce ?</label>
              <div class="chips">
                @for (p of presets; track p.label) {
                  <button type="button" class="chip" [class.chip-dark]="part === p.label" (click)="pickPart(p.label)">{{ p.label }}</button>
                }
              </div>
              <input class="input" [(ngModel)]="title" name="title" maxlength="140" required placeholder="Nom de la pièce (ex. Phare avant gauche Clio 4)">
            </div>

            <div class="grid-2">
              <div class="field">
                <label for="qmake">Marque</label>
                <select id="qmake" class="input" [(ngModel)]="make" name="make" required (ngModelChange)="onMake()">
                  <option value="" disabled>Choisir</option>
                  @for (m of makes; track m) { <option [value]="m">{{ m }}</option> }
                </select>
              </div>
              <div class="field">
                <label for="qmodel">Modèle</label>
                <input id="qmodel" class="input" [(ngModel)]="model" name="model" required maxlength="60" list="qmodels" placeholder="Ex. Golf 4">
                <datalist id="qmodels">@for (m of models(); track m) { <option [value]="m"></option> }</datalist>
              </div>
            </div>

            <div class="grid-2">
              <div class="field">
                <label for="qprice">Prix (DT)</label>
                <input id="qprice" class="input" type="number" inputmode="numeric" min="0" [(ngModel)]="price" name="price" placeholder="Vide = prix à discuter">
              </div>
              <div class="field">
                <label>État</label>
                <div class="chips">
                  @for (c of conditions; track c.value) {
                    <button type="button" class="chip" [class.chip-dark]="condition === c.value" (click)="condition = c.value">{{ c.label }}</button>
                  }
                </div>
              </div>
            </div>

            <div class="grid-2">
              <fr-yes-no label="Livraison possible ?" [(value)]="delivery" />
              <fr-yes-no label="Garantie ?" [(value)]="warranty" />
            </div>

            @if (error()) { <div class="error">{{ error() }}</div> }
            <button type="submit" class="btn btn-primary btn-block big-btn" [disabled]="busy() || uploading()">
              {{ busy() ? 'Publication…' : 'Publier la pièce' }}
            </button>
          </form>
        }
      } @else if (!loadError()) {
        <div class="empty">Chargement…</div>
      }
    </div>
  `,
  styles: `
    .quick { padding-bottom: 60px; }
    .head { gap: 6px; margin-bottom: 8px; }
    .brand { display: inline-flex; align-items: center; gap: 8px; font-weight: 800; }
    .mark { width: 28px; height: 28px; border-radius: 8px; background: var(--lime, #c6f36b); display: inline-flex; align-items: center; justify-content: center; color: var(--forest); }
    .h1 { font-size: 26px; margin: 0; }
    .gap16 { gap: 16px; }
    .gap { gap: 8px; }
    .photo-zone { display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 6px; min-height: 150px; border: 2px dashed #9fb3a6; cursor: pointer; padding: 16px; text-align: center; }
    .photo-zone.has { border-style: solid; }
    .cam { font-size: 40px; }
    .thumbs { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; }
    .thumbs img { width: 84px; height: 84px; object-fit: cover; border-radius: 12px; }
    .add { width: 84px; height: 84px; border-radius: 12px; border: 1.5px dashed #9fb3a6; display: flex; align-items: center; justify-content: center; font-weight: 700; color: var(--green); }
    .chips { display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 8px; }
    .grid-2 { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    .paste summary { cursor: pointer; font-weight: 600; }
    .paste textarea { margin: 10px 0 6px; }
    .note { background: #f4faea; }
    .ok { gap: 10px; }
    .big { font-size: 22px; font-weight: 800; }
    .big-btn { height: 54px; font-size: 17px; }
    @media (max-width: 520px) { .grid-2 { grid-template-columns: 1fr; } }
  `,
})
export class QuickPublishPage implements OnInit {
  @Input() token = '';

  private readonly api = inject(ApiService);

  readonly seller = signal<QuickSeller | null>(null);
  readonly loadError = signal(false);
  readonly photos = signal<string[]>([]);
  readonly uploading = signal(false);
  readonly identifying = signal(false);
  readonly aiNote = signal<string | null>(null);
  readonly busy = signal(false);
  readonly error = signal<string | null>(null);
  readonly done = signal<string | null>(null);
  readonly pasteOpen = signal(false);
  readonly models = signal<string[]>([]);

  readonly presets = PART_PRESETS.slice(0, 18);
  readonly makes = MAKES;
  readonly conditions = CONDITIONS;

  firstFile: File | null = null;
  pasteText = '';
  part = '';
  title = '';
  category: Category = 'AUTRE';
  make = '';
  model = '';
  price: number | null = null;
  delivery: boolean | null = null;
  warranty: boolean | null = null;
  condition: PartCondition = 'BON';

  ngOnInit(): void {
    this.api.quickSeller(this.token).subscribe({
      next: (s) => {
        this.seller.set(s);
        const firstMake = s.makes?.split(',').map((x) => x.trim()).find((m) => this.makes.includes(m));
        if (firstMake) {
          this.make = firstMake;
          this.onMake();
        }
      },
      error: () => this.loadError.set(true),
    });
  }

  async onFiles(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const picked = Array.from(input.files ?? []).slice(0, 8 - this.photos().length);
    input.value = '';
    if (!picked.length) {
      return;
    }
    this.uploading.set(true);
    this.error.set(null);
    const files = await Promise.all(picked.map((f) => shrinkImage(f)));
    if (!this.firstFile) {
      this.firstFile = files[0];
    }
    this.api.quickUpload(this.token, files).subscribe({
      next: (urls) => {
        this.photos.update((p) => [...p, ...urls].slice(0, 8));
        this.uploading.set(false);
      },
      error: (e) => {
        this.uploading.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }

  identify(): void {
    if (!this.firstFile) {
      return;
    }
    this.identifying.set(true);
    this.aiNote.set(null);
    this.api.quickIdentify(this.token, this.firstFile).subscribe({
      next: (r) => {
        this.identifying.set(false);
        this.category = r.category;
        this.condition = r.condition;
        if (r.make && this.makes.includes(r.make)) {
          this.make = r.make;
          this.onMake();
        }
        if (r.model) {
          this.model = r.model;
        }
        this.title = [r.part, this.make, this.model].filter(Boolean).join(' ');
        this.part = '';
        this.aiNote.set(`Pièce reconnue : ${r.part}${r.confidence ? ' (confiance ' + r.confidence + ')' : ''}. Vérifiez la marque et le modèle.${r.note ? ' ' + r.note : ''}`);
      },
      error: (e) => {
        this.identifying.set(false);
        this.aiNote.set(errorMessage(e));
      },
    });
  }

  applyPaste(): void {
    const p = parseListingText(this.pasteText);
    if (p.make && p.make !== this.make) {
      this.make = p.make;
      this.model = '';
      this.onMake();
    }
    if (p.model) {
      this.model = p.model;
    }
    if (p.price) {
      this.price = p.price;
    }
    if (p.category) {
      this.category = p.category;
    }
    if (p.title) {
      this.title = p.title;
      this.part = '';
    }
    this.pasteOpen.set(false);
  }

  pickPart(label: string): void {
    const preset = partPreset(label);
    if (!preset) {
      return;
    }
    this.part = label;
    this.category = preset.category;
    this.title = [label, this.make, this.model].filter(Boolean).join(' ');
  }

  onMake(): void {
    this.models.set(modelsFor(this.make));
    if (this.part) {
      this.title = [this.part, this.make, this.model].filter(Boolean).join(' ');
    }
  }

  publish(): void {
    const s = this.seller();
    if (!s) {
      return;
    }
    if (!this.photos().length) {
      this.error.set('Ajoutez au moins une photo.');
      return;
    }
    if (!this.title.trim() || !this.make || !this.model.trim()) {
      this.error.set('Indiquez la pièce, la marque et le modèle.');
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.api
      .quickPublish(this.token, {
        title: this.title.trim(),
        description: '',
        category: this.category,
        condition: this.condition,
        price: this.price && this.price > 0 ? this.price : null,
        negotiable: true,
        delivery: this.delivery,
        warranty: this.warranty,
        city: s.city || 'Tunis',
        oemReference: '',
        photos: this.photos(),
        fits: [{ make: this.make, model: this.model.trim(), yearFrom: null, yearTo: null }],
      })
      .subscribe({
        next: (l) => {
          this.busy.set(false);
          this.done.set(`${l.id}/${l.slug}`);
          this.seller.update((x) => (x ? { ...x, activeListings: x.activeListings + 1 } : x));
        },
        error: (e) => {
          this.busy.set(false);
          this.error.set(errorMessage(e));
        },
      });
  }

  another(): void {
    this.done.set(null);
    this.photos.set([]);
    this.firstFile = null;
    this.title = '';
    this.part = '';
    this.price = null;
    this.aiNote.set(null);
    this.pasteText = '';
    window.scrollTo({ top: 0 });
  }
}
