import { ChangeDetectionStrategy, Component, EventEmitter, Input, Output, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { GarageService } from '../core/garage.service';
import { MAKES } from '../core/labels';
import { IconComponent } from './icon.component';

@Component({
  selector: 'fr-quick-request',
  standalone: true,
  imports: [FormsModule, RouterLink, IconComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card card-pad stack qr">
      @if (sent()) {
        <div class="stack done">
          @if (forClient) {
            <span class="title">✅ Demande créée et envoyée à {{ sellers() }} vendeur{{ sellers() > 1 ? 's' : '' }}</span>
            <span class="muted">Les vendeurs inscrits aux notifications sont prévenus tout de suite. Les autres sont dans la file WhatsApp ci-dessous.</span>
          } @else {
          <span class="title">✅ Demande envoyée</span>
          <span class="muted">Les vendeurs qui ont ta pièce vont te contacter directement sur WhatsApp. Garde ton téléphone à portée de main.</span>
          }
          <div class="row actions">
            <a class="btn btn-ghost" routerLink="/demandes">Voir les demandes</a>
            <button type="button" class="link" (click)="reset()">Nouvelle demande</button>
          </div>
        </div>
      } @else if (!open()) {
        <button type="button" class="row cta" (click)="start()">
          <span class="icon"><fr-icon name="search" [size]="22" /></span>
          <span class="stack grow">
            @if (forClient) {
              <span class="title">Créer une demande pour un client</span>
              <span class="muted small">Un client te demande une pièce sur Messenger ou par téléphone ? Saisis-la ici : elle part toute seule aux vendeurs.</span>
            } @else {
              <span class="title">Tu ne trouves pas ta pièce ?</span>
              <span class="muted small">Dis-nous ce que tu cherches : les vendeurs te répondent sur WhatsApp. Gratuit, sans compte.</span>
            }
          </span>
          <span class="btn btn-primary go">{{ forClient ? 'Créer' : 'Demander' }}</span>
        </button>
      } @else {
        <form class="stack form" (ngSubmit)="submit()" #f="ngForm">
          <span class="title">{{ forClient ? 'Demande pour un client' : 'Demande une pièce' }}</span>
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
          @if (forClient || !auth.isLoggedIn()) {
            <div class="row two">
              <div class="field">
                <label for="qr-name">{{ forClient ? 'Prénom du client' : 'Ton prénom' }}</label>
                <input id="qr-name" class="input" name="name" [(ngModel)]="name" required maxlength="60" autocomplete="given-name">
              </div>
              <div class="field">
                <label for="qr-wa">{{ forClient ? 'WhatsApp du client' : 'Ton WhatsApp' }}</label>
                <input id="qr-wa" class="input" type="tel" name="whatsapp" [(ngModel)]="whatsapp" required
                       pattern="^[+0-9 ]{8,20}$" inputmode="tel" placeholder="Ex : 22 123 456" autocomplete="tel">
              </div>
            </div>
            @if (!forClient) {
            <span class="muted small">Ton numéro est visible uniquement pour te répondre au sujet de cette pièce.</span>
            }
          }
          @if (error()) { <div class="error">{{ error() }}</div> }
          <div class="row actions">
            <button type="submit" class="btn btn-primary" [disabled]="f.invalid || saving()">{{ saving() ? 'Envoi…' : (forClient ? 'Envoyer aux vendeurs' : 'Envoyer ma demande') }}</button>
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
    @media (max-width: 420px) { .cta { flex-wrap: wrap; } .go { width: 100%; text-align: center; } }
  `,
})
export class QuickRequestComponent {
  @Input() forClient = false;
  @Output() readonly created = new EventEmitter<number>();

  readonly auth = inject(AuthService);
  private readonly api = inject(ApiService);
  private readonly garage = inject(GarageService);

  readonly makes = MAKES;
  readonly open = signal(false);
  readonly sent = signal(false);
  readonly saving = signal(false);
  readonly error = signal<string | null>(null);
  readonly sellers = signal(0);

  description = '';
  make = '';
  model = '';
  year: number | null = null;
  city = '';
  name = '';
  whatsapp = '';

  start(): void {
    if (this.forClient) {
      this.open.set(true);
      return;
    }
    const v = this.garage.vehicle();
    if (v) {
      this.make = this.make || v.make;
      this.model = this.model || v.model;
      this.year = this.year ?? v.year ?? null;
    }
    this.open.set(true);
  }

  reset(): void {
    this.description = '';
    if (this.forClient) {
      this.make = '';
      this.model = '';
      this.year = null;
      this.city = '';
      this.name = '';
      this.whatsapp = '';
    }
    this.sent.set(false);
    this.open.set(true);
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
    };
    if (this.forClient) {
      this.api.createRequestForClient({ ...body, name: this.name.trim(), whatsapp: this.whatsapp.trim() }).subscribe({
        next: (r) => {
          this.saving.set(false);
          this.open.set(false);
          this.sellers.set(r.sellers);
          this.sent.set(true);
          this.created.emit(r.requestId);
        },
        error: (e) => {
          this.error.set(errorMessage(e));
          this.saving.set(false);
        },
      });
      return;
    }
    const request$ = this.auth.isLoggedIn()
      ? this.api.createRequest(body)
      : this.api.createQuickRequest({ ...body, name: this.name.trim(), whatsapp: this.whatsapp.trim() });
    request$.subscribe({
      next: () => {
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
