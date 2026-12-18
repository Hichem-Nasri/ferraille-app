import { YesNoComponent } from './yes-no.component';
import { ChangeDetectionStrategy, Component, EventEmitter, OnDestroy, OnInit, Output, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable, of, switchMap } from 'rxjs';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { CATEGORIES, MAKES } from '../core/labels';
import { Category } from '../core/models';
import { modelsFor, parseListingText } from '../core/quick-parse';
import { PushPromptComponent } from './push-prompt.component';
import { PushService } from '../core/push.service';
import { IconComponent } from './icon.component';
import { MetaPixelService } from '../core/meta-pixel.service';
import { PartRequest } from '../core/models';

export const GUEST_TOKEN_KEY = 'ferraille.publishToken';

const LOW_PRICE = 20;

@Component({
  selector: 'fr-sell-express',
  standalone: true,
  imports: [YesNoComponent, FormsModule, RouterLink, IconComponent, PushPromptComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page stack express">
      @if (done(); as d) {
        <div class="card card-pad stack ok">
          <span class="big">✅ Ton annonce est en ligne&nbsp;!</span>
          <span class="muted">Les acheteurs vont te contacter directement sur WhatsApp.</span>
          <a class="btn btn-ghost" [routerLink]="['/piece', d.id, d.slug]">Voir mon annonce</a>
          <button type="button" class="btn btn-lime" (click)="another()">📸 Publier une autre pièce</button>
          <fr-push-prompt [publishToken]="token" [showOn]="true" />
          <span class="muted small">Garde ce téléphone : la prochaine fois, tu n'auras plus besoin de remettre ton numéro.</span>
        </div>
      } @else {
        <section class="pitch stack">
          <span class="live">● En direct sur Ferraille</span>
          <span class="pitch-big">🔧 {{ openCount() || 'Des' }} clients cherchent des pièces en ce moment</span>
          <span class="pitch-ar" dir="rtl">عندك قطع كراهب؟ حطها بلاش، والحرفاء يكلموك ديراكت 📲</span>
          @if (latest().length) {
            <div class="wanted stack">
              @for (r of latest(); track r.id) {
                <span class="want">🚗 <b>{{ r.make }} {{ r.model }}{{ r.year ? ' ' + r.year : '' }}</b> · {{ short(r.description) }}</span>
              }
            </div>
          }
          <div class="points">
            <span>✅ Gratuit, sans commission</span>
            <span>📲 Les clients t'appellent ou t'écrivent sur WhatsApp</span>
            <span>⏱️ 1 minute, sans e-mail</span>
          </div>
          <a class="btn btn-lime go" href="#vendre-photos" (click)="goToForm($event)">📸 Publier ma première pièce</a>
        </section>
        <div class="stack head" id="vendre-photos">
          <h1 class="h1">Vends ta pièce gratuitement</h1>
          <span class="muted">3 étapes, sans e-mail, sans commission.</span>
        </div>

        <section class="card card-pad stack">
          <span class="step"><b>1</b> Photos de la pièce</span>
          <div class="photos">
            @for (p of previews(); track p; let i = $index) {
              <div class="photo">
                <img [src]="p" alt="">
                <button type="button" class="remove" (click)="removePhoto(i)" [attr.aria-label]="'Retirer la photo ' + (i + 1)">×</button>
              </div>
            }
            @if (previews().length < 8) {
              <label class="add" [class.empty]="!previews().length">
                <input type="file" accept="image/*" multiple (change)="onFiles($event)" hidden>
                <fr-icon name="camera" [size]="previews().length ? 26 : 34" />
                <span>{{ previews().length ? 'Ajouter' : 'Prendre ou choisir des photos' }}</span>
              </label>
            }
          </div>
        </section>

        <section class="card card-pad stack">
          <span class="step"><b>2</b> Décris ta pièce en une ligne</span>
          <input class="input big-input" name="text" [(ngModel)]="text" (ngModelChange)="onText()" maxlength="140"
                 placeholder="Ex : moteur golf 4 1.6 essence 600 dt" autocomplete="off">
          @if (text.trim().length > 2) {
            <div class="chips">
              <button type="button" class="chip" [class.miss]="!make" (click)="carFieldsOpen = true">Marque : {{ make || '?' }}</button>
              <button type="button" class="chip" [class.miss]="!model" (click)="carFieldsOpen = true">Modèle : {{ model || '?' }}</button>
              <span class="chip">Catégorie : {{ categoryLabel() }}</span>
              <span class="chip">Prix : {{ price ? price + ' DT' : 'à discuter' }}</span>
            </div>
          }
          @if (text.trim().length > 2 && (carFieldsOpen || !make || !model)) {
            <div class="row two">
              <select class="input" name="make" [(ngModel)]="make" (ngModelChange)="onMake()">
                <option value="">Marque</option>
                @for (m of makes; track m) { <option [value]="m">{{ m }}</option> }
              </select>
              <input class="input" name="model" [(ngModel)]="model" placeholder="Modèle" maxlength="60" [attr.list]="'express-models'">
              <datalist id="express-models">
                @for (m of models(); track m) { <option [value]="m"></option> }
              </datalist>
            </div>
          }
          @if (text.trim().length > 2) {
            @if (lowPriceWarning(); as lp) {
              <div class="low-price stack">
                <span class="strong">⚠️ Prix : {{ lp }} DT seulement, c'est bien ça ?</span>
                <span class="small">Vérifie qu'il ne manque pas un zéro (par exemple {{ lp * 10 }} DT).</span>
                <div class="row gap8 wrap">
                  <button type="button" class="btn btn-primary" (click)="confirmLowPrice()">Oui, {{ lp }} DT</button>
                  <button type="button" class="btn btn-ghost" (click)="fixLowPrice()">Corriger le prix</button>
                </div>
              </div>
            }
            <div class="row two">
              <select class="input" name="category" [(ngModel)]="category">
                @for (c of categories; track c.value) { <option [value]="c.value">{{ c.label }}</option> }
              </select>
              <input class="input" type="number" name="price" [(ngModel)]="price" (ngModelChange)="onPriceInput()" placeholder="Prix (DT)" min="0" inputmode="numeric">
            </div>
            <div class="row two">
              <fr-yes-no label="Livraison possible ?" [(value)]="delivery" />
              <fr-yes-no label="Garantie ?" [(value)]="warranty" />
            </div>
          }
        </section>

        <section class="card card-pad stack">
          <span class="step"><b>3</b> {{ needsGuestContact() || needsUserWhatsapp() ? 'Ton contact' : 'Ville' }}</span>
          @if (needsUserWhatsapp()) {
            <input class="input" type="tel" name="userWhatsapp" [(ngModel)]="whatsapp" placeholder="Ton WhatsApp (ex : 22 123 456)" inputmode="tel" autocomplete="tel">
          }
          @if (needsGuestContact()) {
            <div class="row two">
              <input class="input" name="name" [(ngModel)]="name" placeholder="Prénom ou nom de ta casse" maxlength="60" autocomplete="name">
              <input class="input" type="tel" name="whatsapp" [(ngModel)]="whatsapp" placeholder="WhatsApp (ex : 22 123 456)" inputmode="tel" autocomplete="tel">
            </div>
            <input class="input" type="email" name="notifyEmail" [(ngModel)]="notifyEmail" maxlength="160" inputmode="email"
                   placeholder="E-mail (facultatif) pour être prévenu des clients" autocomplete="email">
          }
          <input class="input" name="city" [(ngModel)]="city" placeholder="Ville (ex : Tunis, Sfax…)" maxlength="80">
          @if (needsGuestContact()) {
            <label class="row check small"><input type="checkbox" name="pro" [(ngModel)]="pro"> Je suis une casse / un professionnel</label>
          }
        </section>

        @if (error()) { <div class="error">{{ error() }}</div> }
        <button type="button" class="btn btn-lime cta" (click)="publish()" [disabled]="busy()">
          {{ busy() ? 'Publication…' : 'Publier gratuitement' }}
        </button>
        <div class="row links">
          <button type="button" class="link" (click)="detailed.emit()">Formulaire détaillé</button>
          @if (!auth.isLoggedIn()) {
            <a class="link" routerLink="/connexion" [queryParams]="{ redirect: '/vendre' }">J'ai déjà un compte</a>
          }
        </div>
      }
    </div>
  `,
  styles: `
    .low-price { background: #fff8e6; border: 1.5px solid #f1a90a; border-radius: 12px; padding: 12px; gap: 6px; }
    .pitch { background: #0e3b2e; color: #fff; border-radius: 20px; padding: 18px; gap: 10px; }
    .live { color: #ff6b6b; font-weight: 800; font-size: 13px; letter-spacing: .3px; }
    .pitch-big { font-size: 22px; font-weight: 800; line-height: 1.25; }
    .pitch-ar { font-size: 17px; color: #c6f36b; font-weight: 700; }
    .wanted { gap: 6px; background: rgba(255,255,255,.08); border-radius: 12px; padding: 10px 12px; }
    .want { font-size: 14px; }
    .want b { color: #c6f36b; }
    .points { display: flex; flex-direction: column; gap: 4px; font-size: 15px; }
    .go { align-self: stretch; justify-content: center; font-size: 17px; font-weight: 800; }
    .express { gap: 14px; max-width: 560px; margin: 0 auto; }
    .head { gap: 4px; }
    .step { font-weight: 700; font-size: 17px; display: flex; align-items: center; gap: 10px; }
    .step b { width: 30px; height: 30px; border-radius: 50%; background: var(--lime, #c6f36b); color: var(--green-ink, #0e3b2e); display: inline-flex; align-items: center; justify-content: center; font-size: 16px; }
    .photos { display: grid; grid-template-columns: repeat(4, 1fr); gap: 8px; }
    .photo { position: relative; aspect-ratio: 1; border-radius: 12px; overflow: hidden; }
    .photo img { width: 100%; height: 100%; object-fit: cover; display: block; }
    .remove { position: absolute; top: 4px; right: 4px; width: 26px; height: 26px; border-radius: 50%; border: 0; background: rgba(0, 0, 0, 0.6); color: #fff; font-size: 18px; line-height: 1; cursor: pointer; }
    .add { aspect-ratio: 1; border: 2px dashed var(--line, #cfd8d3); border-radius: 12px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px; font-size: 13px; font-weight: 600; cursor: pointer; text-align: center; color: var(--green, #0f7a45); }
    .add.empty { grid-column: 1 / -1; aspect-ratio: auto; padding: 34px 12px; font-size: 16px; }
    .big-input { font-size: 17px; }
    .chips { display: flex; flex-wrap: wrap; gap: 6px; }
    .chip { border: 0; cursor: pointer; font-family: inherit; background: var(--green-soft, #e3f3e8); color: var(--green, #0f7a45); font-size: 13px; font-weight: 600; padding: 5px 10px; border-radius: 999px; }
    .chip.miss { background: #fdecea; color: #b42318; }
    .two { gap: 8px; }
    .two > * { flex: 1; min-width: 0; }
    .check { gap: 8px; align-items: center; }
    .cta { font-size: 18px; padding: 16px; }
    .links { justify-content: space-between; flex-wrap: wrap; gap: 8px; }
    .ok { gap: 12px; text-align: center; }
    .big { font-size: 22px; font-weight: 800; }
  `,
})
export class SellExpressComponent implements OnInit, OnDestroy {
  ngOnInit(): void {
    this.loadPitch();
  }

  private readonly pixel = inject(MetaPixelService);
  readonly openCount = signal(0);
  readonly latest = signal<PartRequest[]>([]);

  loadPitch(): void {
    this.api.requests({}).subscribe({
      next: (p) => {
        this.openCount.set(p.totalElements);
        this.latest.set(p.content.filter((r) => r.status === 'OPEN').slice(0, 3));
      },
      error: () => undefined,
    });
  }

  short(text: string): string {
    const flat = text.replace(/\s+/g, ' ').trim();
    return flat.length > 48 ? flat.slice(0, 47) + '…' : flat;
  }

  goToForm(event: Event): void {
    event.preventDefault();
    document.getElementById('vendre-photos')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  @Output() readonly detailed = new EventEmitter<void>();

  private readonly api = inject(ApiService);
  private readonly push = inject(PushService);
  readonly auth = inject(AuthService);

  readonly makes = MAKES;
  readonly categories = CATEGORIES;
  readonly previews = signal<string[]>([]);
  readonly models = signal<string[]>([]);
  readonly busy = signal(false);
  readonly error = signal<string | null>(null);
  readonly done = signal<{ id: number; slug: string } | null>(null);

  private files: File[] = [];
  token: string | null = readToken();
  text = '';
  title = '';
  make = '';
  model = '';
  category: Category = 'AUTRE';
  price: number | null = null;
  delivery: boolean | null = null;
  warranty: boolean | null = null;
  name = '';
  whatsapp = '';
  notifyEmail = '';
  city = this.auth.user()?.city ?? '';
  pro = false;

  needsGuestContact(): boolean {
    return !this.auth.isLoggedIn() && !this.token;
  }

  needsUserWhatsapp(): boolean {
    const user = this.auth.user();
    return !!user && !user.hasContact;
  }

  ngOnDestroy(): void {
    this.previews().forEach((u) => URL.revokeObjectURL(u));
  }

  onFiles(event: Event): void {
    const input = event.target as HTMLInputElement;
    const picked = Array.from(input.files ?? []).slice(0, 8 - this.files.length);
    input.value = '';
    this.files = [...this.files, ...picked];
    this.previews.update((p) => [...p, ...picked.map((f) => URL.createObjectURL(f))]);
    this.error.set(null);
  }

  removePhoto(i: number): void {
    URL.revokeObjectURL(this.previews()[i]);
    this.files = this.files.filter((_, k) => k !== i);
    this.previews.update((p) => p.filter((_, k) => k !== i));
  }

  carFieldsOpen = false;

  onText(): void {
    const p = parseListingText(this.text);
    this.title = p.title || this.text.trim();
    if (p.make && p.make !== this.make) {
      this.make = p.make;
      this.model = '';
      this.onMake();
    }
    if (p.model) {
      this.model = p.model;
    }
    if (p.category) {
      this.category = p.category;
    }
    if (this.text.trim().length > 2 && (!this.make || !this.model)) {
      this.carFieldsOpen = true;
    }
    if (p.price && !this.priceTouched) {
      this.price = p.price;
      this.lowPriceOk = false;
    }
  }

  priceTouched = false;
  lowPriceOk = false;
  readonly lowPriceWarning = signal<number | null>(null);

  onPriceInput(): void {
    this.priceTouched = true;
    this.lowPriceOk = false;
    this.lowPriceWarning.set(null);
  }

  confirmLowPrice(): void {
    this.lowPriceOk = true;
    this.lowPriceWarning.set(null);
    this.publish();
  }

  fixLowPrice(): void {
    this.lowPriceWarning.set(null);
    this.price = null;
    this.priceTouched = true;
    setTimeout(() => (document.querySelector('input[name=price]') as HTMLInputElement | null)?.focus(), 30);
  }

  onMake(): void {
    this.models.set(modelsFor(this.make));
  }

  categoryLabel(): string {
    return CATEGORIES.find((c) => c.value === this.category)?.label ?? 'Autre';
  }

  publish(): void {
    this.error.set(null);
    if (!this.files.length) {
      this.error.set('Ajoute au moins une photo de la pièce.');
      return;
    }
    if (this.text.trim().length < 3) {
      this.error.set('Écris en une ligne quelle pièce tu vends.');
      return;
    }
    if (!this.make || !this.model.trim()) {
      this.error.set('Indique la marque et le modèle de la voiture.');
      return;
    }
    if (this.price !== null && this.price > 0 && this.price < LOW_PRICE && !this.lowPriceOk) {
      this.lowPriceWarning.set(this.price);
      return;
    }
    if (this.needsGuestContact() && (!this.name.trim() || !/^[+0-9 ]{8,20}$/.test(this.whatsapp.trim()))) {
      this.error.set('Indique ton prénom et un numéro WhatsApp valide.');
      return;
    }
    if (this.needsUserWhatsapp() && !/^[+0-9 ]{8,20}$/.test(this.whatsapp.trim())) {
      this.error.set('Indique un numéro WhatsApp valide pour que les acheteurs te contactent.');
      return;
    }
    this.busy.set(true);
    this.push.askPermission();
    if (this.auth.isLoggedIn()) {
      this.publishAsUser();
      return;
    }
    const token$ = this.token
      ? of(this.token)
      : this.api
          .startGuestSeller({
            name: this.name.trim(),
            whatsapp: this.whatsapp.trim(),
            city: this.city.trim() || undefined,
            shopName: this.pro ? this.name.trim() : undefined,
            email: this.notifyEmail.trim() || undefined,
          })
          .pipe(
            switchMap((link) => {
              this.token = link.token;
              try {
                localStorage.setItem(GUEST_TOKEN_KEY, link.token);
              } catch {
                this.token = link.token;
              }
              return of(link.token);
            }),
          );
    token$
      .pipe(
        switchMap((token) =>
          this.api.quickUpload(token, this.files).pipe(
            switchMap((photos) =>
              this.api.quickPublish(token, {
                title: (this.title || this.text).trim().slice(0, 140),
                description: this.text.trim(),
                category: this.category,
                condition: 'BON',
                price: this.price && this.price > 0 ? this.price : null,
                negotiable: true,
                delivery: this.delivery,
                warranty: this.warranty,
                city: this.city.trim() || 'Tunis',
                oemReference: '',
                photos,
                fits: [{ make: this.make, model: this.model.trim(), yearFrom: null, yearTo: null }],
              }),
            ),
          ),
        ),
      )
      .subscribe({
        next: (l) => {
          this.busy.set(false);
          this.done.set({ id: l.id, slug: l.slug });
          this.pixel.registration();
          window.scrollTo({ top: 0 });
          void this.push.enableIfAllowed({ publishToken: this.token });
          rememberGuestListing(l.id);
        },
        error: (e) => {
          this.busy.set(false);
          if (e?.status === 404 && this.token) {
            this.token = null;
            try {
              localStorage.removeItem(GUEST_TOKEN_KEY);
            } catch {
              this.token = null;
            }
          }
          this.error.set(errorMessage(e));
        },
      });
  }

  private body(photos: string[]) {
    return {
      title: (this.title || this.text).trim().slice(0, 140),
      description: this.text.trim(),
      category: this.category,
      condition: 'BON' as const,
      price: this.price && this.price > 0 ? this.price : null,
      negotiable: true,
      delivery: this.delivery,
      warranty: this.warranty,
      city: this.city.trim() || 'Tunis',
      oemReference: '',
      photos,
      fits: [{ make: this.make, model: this.model.trim(), yearFrom: null, yearTo: null }],
    };
  }

  private publishAsUser(): void {
    this.ensureContact()
      .pipe(
        switchMap(() => this.api.uploadPhotos(this.files)),
        switchMap((photos) => this.api.createListing(this.body(photos))),
      )
      .subscribe({
        next: (l) => {
          this.busy.set(false);
          this.done.set({ id: l.id, slug: l.slug });
          this.pixel.registration();
          void this.push.enableIfAllowed();
          window.scrollTo({ top: 0 });
        },
        error: (e) => {
          this.busy.set(false);
          this.error.set(errorMessage(e));
        },
      });
  }

  private ensureContact(): Observable<unknown> {
    const user = this.auth.user();
    if (!user || user.hasContact) {
      return of(null);
    }
    return this.api
      .updateProfile({
        fullName: user.fullName,
        phone: user.phone,
        whatsapp: this.whatsapp.trim(),
        facebookUrl: user.facebookUrl,
        city: user.city ?? (this.city.trim() || 'Tunis'),
        sellerType: user.sellerType,
        shopName: user.shopName,
      })
      .pipe(
        switchMap((updated) => {
          this.auth.setUser(updated);
          return of(updated);
        }),
      );
  }

  another(): void {
    this.previews().forEach((u) => URL.revokeObjectURL(u));
    this.previews.set([]);
    this.files = [];
    this.text = '';
    this.title = '';
    this.price = null;
    this.priceTouched = false;
    this.lowPriceOk = false;
    this.carFieldsOpen = false;
    this.done.set(null);
    window.scrollTo({ top: 0 });
  }
}

function readToken(): string | null {
  try {
    return localStorage.getItem(GUEST_TOKEN_KEY);
  } catch {
    return null;
  }
}

export function rememberGuestListing(id: number): void {
  try {
    const raw = JSON.parse(localStorage.getItem('ferraille.myListings') || '[]');
    const ids = Array.isArray(raw) ? raw.filter((x) => typeof x === 'number') : [];
    localStorage.setItem('ferraille.myListings', JSON.stringify([id, ...ids.filter((x) => x !== id)].slice(0, 200)));
  } catch {
    return;
  }
}
