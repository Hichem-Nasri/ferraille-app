import { ChangeDetectionStrategy, Component, Input, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { MetaPixelService } from '../core/meta-pixel.service';
import { OrderMode } from '../core/models';

@Component({
  selector: 'fr-order-form',
  standalone: true,
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (!open()) {
      <button type="button" class="btn btn-primary btn-block order-btn" (click)="start()">🛒 Commander cette pièce</button>
      <span class="small muted center">Sans paiement en ligne · le vendeur confirme et tu paies à la remise</span>
    } @else {
      <form class="card card-pad stack gap8 order-form" id="order-form" (ngSubmit)="submit()">
        <strong>🛒 Commander : {{ title }}</strong>
        <label class="stack gap4">
          <span class="small">Ton nom</span>
          <input class="input" name="name" [(ngModel)]="name" autocomplete="name" required maxlength="80" />
        </label>
        <label class="stack gap4">
          <span class="small">Ton téléphone (WhatsApp de préférence)</span>
          <input class="input" name="phone" [(ngModel)]="phone" type="tel" inputmode="tel" autocomplete="tel" required placeholder="20 123 456" />
        </label>
        <label class="stack gap4">
          <span class="small">Ta ville</span>
          <input class="input" name="city" [(ngModel)]="city" autocomplete="address-level2" required maxlength="60" placeholder="Ex. Sfax" />
        </label>
        <span class="small">Comment récupérer la pièce ?</span>
        <div class="modes">
          @for (m of modes; track m.id) {
            <label class="mode" [class.on]="mode === m.id">
              <input type="radio" name="mode" [value]="m.id" [(ngModel)]="mode" />
              <span class="stack gap2"><b>{{ m.label }}</b><span class="small muted">{{ m.hint }}</span></span>
            </label>
          }
        </div>
        <label class="stack gap4">
          <span class="small">Une précision ? (facultatif)</span>
          <input class="input" name="note" [(ngModel)]="note" maxlength="300" placeholder="Ex. année, moteur, heure pour appeler" />
        </label>
        @if (error()) {
          <span class="error small">{{ error() }}</span>
        }
        <button type="submit" class="btn btn-primary btn-block" [disabled]="busy()">{{ busy() ? 'Envoi…' : 'Envoyer la commande' }}</button>
        <span class="small muted">Le vendeur reçoit ta commande sur WhatsApp. Ton numéro ne lui est donné que s'il accepte.</span>
      </form>
    }
  `,
  styles: [`
    .order-btn { font-size: 17px; padding: 14px; }
    .center { text-align: center; display: block; }
    .gap2 { gap: 2px; } .gap4 { gap: 4px; } .gap8 { gap: 8px; }
    .modes { display: flex; flex-direction: column; gap: 8px; }
    .mode { display: flex; gap: 10px; align-items: flex-start; padding: 10px 12px; border: 1px solid var(--border, #dfe3dc); border-radius: 12px; cursor: pointer; }
    .mode.on { border-color: var(--primary, #0f7a45); background: #eef7f1; }
    .mode input { margin-top: 4px; }
    .error { color: #c0392b; }
  `],
})
export class OrderFormComponent {
  @Input({ required: true }) listingId!: number;
  @Input() title = '';
  @Input() price: number | null = null;

  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly pixel = inject(MetaPixelService);

  readonly open = signal(false);
  readonly busy = signal(false);
  readonly error = signal<string | null>(null);

  readonly modes: { id: OrderMode; label: string; hint: string }[] = [
    { id: 'LOUAGE', label: '🚐 Envoi par louage (conseillé)', hint: 'Le vendeur met la pièce dans un louage vers ta ville, tu la récupères à la station. Tu paies avant l’envoi (D17, Flouci ou virement).' },
    { id: 'LIVRAISON', label: '🚚 Livraison', hint: 'Le vendeur te livre (frais à voir avec lui).' },
    { id: 'RETRAIT', label: '📍 Je passe la récupérer', hint: 'Tu vas chez le vendeur, tu vérifies la pièce sur place.' },
  ];

  name = '';
  phone = '';
  city = '';
  mode: OrderMode = 'LOUAGE';
  note = '';

  start(): void {
    const u = this.auth.user();
    if (u) {
      this.name = this.name || u.displayName || u.fullName || '';
      this.phone = this.phone || u.whatsapp || u.phone || '';
    }
    this.open.set(true);
    this.pixel.orderStart({ id: this.listingId, title: this.title, price: this.price });
    setTimeout(() => document.getElementById('order-form')?.scrollIntoView({ behavior: 'smooth', block: 'center' }), 50);
  }

  submit(): void {
    if (this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    let source: string | null = null;
    try {
      source = sessionStorage.getItem('ferraille.src');
    } catch {
      source = null;
    }
    this.api.createPieceOrder({ listingId: this.listingId, name: this.name, phone: this.phone, city: this.city, mode: this.mode, note: this.note, source }).subscribe({
      next: (r) => {
        this.pixel.order({ id: this.listingId, title: this.title, price: this.price }, this.mode, r.token);
        this.router.navigate(['/commande', r.token]);
      },
      error: (e) => { this.error.set(errorMessage(e)); this.busy.set(false); },
    });
  }
}
