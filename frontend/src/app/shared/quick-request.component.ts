import { ChangeDetectionStrategy, Component, Input, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { GarageService } from '../core/garage.service';
import { MAKES } from '../core/labels';
import { MetaPixelService } from '../core/meta-pixel.service';
import { IconComponent } from './icon.component';
import { RequestSellersComponent, RequestSummary, rememberMyRequest } from './request-sellers.component';
import { rememberFollowedRequest } from '../core/my-requests';

@Component({
  selector: 'fr-quick-request',
  standalone: true,
  imports: [FormsModule, RouterLink, IconComponent, RequestSellersComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card card-pad stack qr">
      @if (sent()) {
        <div class="stack done">
          <span class="title">✅ Demande envoyée</span>
          @if (followToken(); as t) {
            <a class="follow" [routerLink]="['/ma-demande', t]">
              <span class="rtl strong">📌 طلبك وصل للبيّاعة. ارجع هنا تشوف شكون عندو القطعة</span>
              <span class="small">Suis ta demande ici : les vendeurs qui ont ta pièce s'afficheront sur cette page. Garde-la sur ton téléphone.</span>
              <span class="btn btn-primary">Suivre ma demande →</span>
            </a>
          }
          <span class="muted">On l'a transmise aux vendeurs. Pour aller plus vite, écris-leur toi-même :</span>
          @if (created(); as c) { <fr-request-sellers [request]="c" /> }
          <div class="row actions">
            <a class="btn btn-ghost" routerLink="/demandes">Voir les demandes</a>
            <button type="button" class="link" (click)="reset()">Nouvelle demande</button>
          </div>
        </div>
      } @else if (!open()) {
        <button type="button" class="row cta" (click)="start()">
          <span class="icon"><fr-icon name="search" [size]="22" /></span>
          <span class="stack grow">
            <span class="title">{{ headline }}</span>
            <span class="muted small">{{ subtitle }}</span>
          </span>
          <span class="btn btn-primary go">Demander</span>
        </button>
      } @else {
        <form class="stack form" (ngSubmit)="submit()" #f="ngForm">
          <span class="title">Demande une pièce</span>
          <div class="field">
            <label for="qr-vin">Numéro VIN / châssis (facultatif)</label>
            <div class="row vin">
              <input id="qr-vin" class="input" name="vin" [(ngModel)]="vin" maxlength="25" autocapitalize="characters"
                     placeholder="17 caractères, sur la carte grise (case E)">
              <button type="button" class="btn btn-ghost" [disabled]="vinBusy() || !vin.trim()" (click)="readVin()">{{ vinBusy() ? '…' : 'Lire' }}</button>
            </div>
            @if (vinNote()) { <span class="muted small">{{ vinNote() }}</span> }
          </div>
          <div class="field">
            <label for="qr-piece">Pièce recherchée</label>
            <input id="qr-piece" class="input" name="description" [(ngModel)]="description" required minlength="3" maxlength="500"
                   placeholder="Ex : phare avant droit, boîte de vitesses…">
          </div>
          <div class="row two">
            <div class="field">
              <label for="qr-make">Marque</label>
              <select id="qr-make" class="input" name="make" [(ngModel)]="make" required>
                <option value="" disabled>Choisir</option>
                @for (m of makes; track m) { <option [value]="m">{{ m }}</option> }
                <option value="Autre">Autre</option>
              </select>
            </div>
            <div class="field">
              <label for="qr-model">Modèle</label>
              <input id="qr-model" class="input" name="model" [(ngModel)]="model" required maxlength="60" placeholder="Ex : 208">
            </div>
          </div>
          <div class="row two">
            <div class="field">
              <label for="qr-year">Année (facultatif)</label>
              <input id="qr-year" class="input" type="number" name="year" [(ngModel)]="year" min="1950" max="2100" inputmode="numeric">
            </div>
            <div class="field">
              <label for="qr-city">Ville (facultatif)</label>
              <input id="qr-city" class="input" name="city" [(ngModel)]="city" maxlength="80">
            </div>
          </div>
          <div class="field">
            <label for="qr-photo">Photo de la pièce ou de la carte grise (facultatif)</label>
            <input id="qr-photo" class="input" type="file" accept="image/jpeg,image/png,image/webp" (change)="pickPhoto($event)">
            @if (uploading()) { <span class="muted small">Envoi de la photo…</span> }
            @if (photoUrl) { <img class="thumb" [src]="photoUrl" alt="Photo jointe" width="96" height="96"> }
            <span class="muted small">Une photo aide le vendeur à reconnaître la bonne pièce.</span>
          </div>
          @if (!auth.isLoggedIn()) {
            <div class="row two">
              <div class="field">
                <label for="qr-name">Ton prénom</label>
                <input id="qr-name" class="input" name="name" [(ngModel)]="name" required maxlength="60" autocomplete="given-name">
              </div>
              <div class="field">
                <label for="qr-wa">Ton WhatsApp</label>
                <input id="qr-wa" class="input" type="tel" name="whatsapp" [(ngModel)]="whatsapp" required
                       pattern="^[+0-9 ]{8,20}$" inputmode="tel" placeholder="Ex : 22 123 456" autocomplete="tel">
              </div>
            </div>
            <span class="muted small">Ton numéro est visible uniquement pour te répondre au sujet de cette pièce.</span>
          }
          @if (error()) { <div class="error">{{ error() }}</div> }
          <div class="row actions">
            <button type="submit" class="btn btn-primary" [disabled]="f.invalid || saving() || uploading()">{{ saving() ? 'Envoi…' : 'Envoyer ma demande' }}</button>
            <button type="button" class="link" (click)="open.set(false)">Annuler</button>
          </div>
        </form>
      }
    </div>
  `,
  styles: `
    .qr { border: 2px solid var(--green-soft); }
    .cta { width: 100%; gap: 12px; background: none; border: 0; padding: 0; text-align: left; cursor: pointer; color: inherit; font: inherit; align-items: center; }
    .icon { width: 44px; height: 44px; border-radius: 12px; background: var(--green-soft); color: var(--green); display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
    .title { font-weight: 700; font-size: 16px; }
    .go { flex-shrink: 0; }
    .form { gap: 12px; }
    .two { gap: 10px; }
    .two .field { flex: 1; min-width: 0; }
    .actions { gap: 12px; align-items: center; flex-wrap: wrap; }
    .done { gap: 8px; }
    .follow { display: flex; flex-direction: column; gap: 6px; background: #eef6e6; border: 2px solid #c6f36b; border-radius: 16px; padding: 14px; text-decoration: none; color: inherit; }
    .follow .rtl { direction: rtl; text-align: right; }
    .vin { gap: 8px; }
    .vin .input { flex: 1; min-width: 0; text-transform: uppercase; }
    .thumb { width: 96px; height: 96px; object-fit: cover; border-radius: 10px; }
    @media (max-width: 420px) { .cta { flex-wrap: wrap; } .go { width: 100%; text-align: center; } }
  `,
})
export class QuickRequestComponent implements OnInit {
  @Input() autoOpen = false;
  @Input() presetMake: string | null = null;
  @Input() presetModel: string | null = null;
  @Input() headline = 'Tu ne trouves pas ta pièce ?';
  @Input() subtitle = 'Dis-nous ce que tu cherches : les vendeurs te répondent, et on te prévient dès que la pièce est publiée. Gratuit, sans compte.';

  readonly auth = inject(AuthService);
  private readonly api = inject(ApiService);
  private readonly garage = inject(GarageService);
  private readonly pixel = inject(MetaPixelService);

  readonly makes = MAKES;
  readonly open = signal(false);
  readonly sent = signal(false);
  readonly followToken = signal<string | null>(null);
  readonly saving = signal(false);
  readonly error = signal<string | null>(null);
  readonly created = signal<RequestSummary | null>(null);
  readonly uploading = signal(false);
  readonly vinBusy = signal(false);
  readonly vinNote = signal<string | null>(null);
  vin = '';
  photoUrl: string | null = null;

  description = '';
  make = '';
  model = '';
  year: number | null = null;
  city = '';
  name = '';
  whatsapp = '';

  ngOnInit(): void {
    if (this.autoOpen) {
      this.start();
    }
  }

  start(): void {
    const v = this.garage.vehicle();
    if (v) {
      this.make = this.make || v.make;
      this.model = this.model || v.model || '';
      this.year = this.year ?? v.year ?? null;
      this.vin = this.vin || v.vin || '';
    } else if (this.presetMake && this.makes.includes(this.presetMake)) {
      this.make = this.make || this.presetMake;
      this.model = this.model || this.presetModel || '';
    }
    this.open.set(true);
  }

  reset(): void {
    this.description = '';
    this.photoUrl = null;
    this.vin = '';
    this.vinNote.set(null);
    this.created.set(null);
    this.sent.set(false);
    this.open.set(true);
  }

  readVin(): void {
    this.vinBusy.set(true);
    this.vinNote.set(null);
    this.api.vinLookup(this.vin.trim()).subscribe({
      next: (v) => {
        this.vin = v.vin;
        if (v.make) {
          const known = this.makes.find((m) => m.toLowerCase() === v.make!.toLowerCase());
          this.make = known ?? 'Autre';
        }
        if (v.model && !this.model.trim()) {
          this.model = v.model;
        }
        if (v.year && !this.year) {
          this.year = v.year;
        }
        const found = [v.make, v.model, v.year ? `${v.year} (année probable)` : null].filter(Boolean).join(' · ');
        this.vinNote.set(found ? `✓ ${found} — vérifie et complète si besoin.` : 'VIN enregistré : les vendeurs le recevront avec ta demande.');
        this.vinBusy.set(false);
      },
      error: (e) => {
        this.vinNote.set(errorMessage(e));
        this.vinBusy.set(false);
      },
    });
  }

  pickPhoto(event: Event): void {
    const file = (event.target as HTMLInputElement).files?.[0];
    if (!file) {
      return;
    }
    this.uploading.set(true);
    this.error.set(null);
    this.api.uploadRequestPhoto(file).subscribe({
      next: (url) => { this.photoUrl = url; this.uploading.set(false); },
      error: (e) => { this.error.set(errorMessage(e)); this.uploading.set(false); },
    });
  }

  submit(): void {
    this.saving.set(true);
    this.error.set(null);
    const body = {
      make: this.make,
      model: this.model.trim(),
      year: this.year || null,
      description: this.description.trim(),
      city: this.city.trim() || undefined,
      photoUrl: this.photoUrl,
      vin: this.vin.trim() || null,
    };
    const request$ = this.auth.isLoggedIn()
      ? this.api.createRequest(body)
      : this.api.createQuickRequest({ ...body, name: this.name.trim(), whatsapp: this.whatsapp.trim() });
    request$.subscribe({
      next: (r) => {
        rememberMyRequest(r.id);
        if (r.followToken) {
          rememberFollowedRequest(r.followToken, `${r.description} · ${r.make} ${r.model}`);
          this.followToken.set(r.followToken);
        }
        this.pixel.lead(r.make);
        this.created.set({ id: r.id, make: r.make, model: r.model, year: r.year, description: r.description });
        this.saving.set(false);
        this.open.set(false);
        this.sent.set(true);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.saving.set(false);
      },
    });
  }
}
