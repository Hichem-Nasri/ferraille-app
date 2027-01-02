import { ChangeDetectionStrategy, Component, DestroyRef, Input, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { displayPhone, phoneLink, whatsappLink } from '../core/contact';
import { OrderMode, PieceOrderView } from '../core/models';

@Component({
  selector: 'fr-order-buyer-page',
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page order">
      @if (error()) {
        <div class="card card-pad stack">
          <h1 class="h1">Commande introuvable</h1>
          <a routerLink="/" class="btn btn-primary">Retour à l'accueil</a>
        </div>
      }
      @if (view(); as v) {
        <div class="card piece">
          @if (v.photo) { <img [src]="v.photo" alt="" /> }
          <div class="stack gap4">
            <span class="small muted">Ta commande</span>
            <strong>{{ v.piece }}</strong>
            <span class="small muted">{{ v.price ? v.price + ' DT · ' : '' }}{{ v.sellerName }}{{ v.sellerCity ? ' · ' + v.sellerCity : '' }}</span>
          </div>
        </div>

        @switch (v.status) {
          @case ('NEW') {
            <div class="card card-pad stack status wait">
              <strong>⏳ Commande envoyée au vendeur</strong>
              <span>Il la reçoit sur WhatsApp et doit l'accepter. Tu seras prévenu sur WhatsApp dès qu'il répond.</span>
              <span class="small muted">Mode demandé : {{ modeLabel(v.mode) }} · {{ v.city }}</span>
              <span class="small muted">Garde cette page : elle se met à jour toute seule.</span>
              <button type="button" class="link" [disabled]="busy()" (click)="answer('CANCEL')">Annuler ma commande</button>
            </div>
          }
          @case ('ACCEPTED') {
            <div class="card card-pad stack status ok">
              <strong>✅ Le vendeur a accepté ta commande</strong>
              <span>Remise : <b>{{ modeLabel(v.finalMode || v.mode) }}</b></span>
              <span class="small">{{ modeHint(v.finalMode || v.mode) }}</span>
              @if (v.sellerPhone) {
                <span class="small muted">Contacte-le pour fixer les détails (prix de la livraison, heure, station de louage) :</span>
                <div class="row gap8">
                  <a class="btn btn-primary grow" [href]="wa(v)" target="_blank" rel="noopener">WhatsApp</a>
                  <a class="btn btn-ghost grow" [href]="call(v.sellerPhone)">{{ shown(v.sellerPhone) }}</a>
                </div>
              }
              <span class="small muted">💡 Vérifie la pièce avant de payer.</span>
            </div>
            <div class="card card-pad stack">
              <strong>Tu as reçu la pièce ?</strong>
              <div class="row gap8">
                <button type="button" class="btn btn-primary grow" [disabled]="busy()" (click)="answer('RECEIVED')">✅ Oui, reçue</button>
                <button type="button" class="btn btn-ghost grow" [disabled]="busy()" (click)="answer('NOT_RECEIVED')">❌ Non</button>
              </div>
              <button type="button" class="link" [disabled]="busy()" (click)="answer('CANCEL')">Annuler ma commande</button>
            </div>
          }
          @case ('DONE') {
            <div class="card card-pad stack status ok">
              <strong>🎉 Merci ! Bonne route avec ta pièce</strong>
              <span>Besoin d'une autre pièce ? Publie une demande, les vendeurs te répondent.</span>
              <a routerLink="/demandes" class="btn btn-primary">Demander une pièce</a>
            </div>
          }
          @case ('NOT_DONE') {
            <div class="card card-pad stack status bad">
              <strong>Désolé que ça n'ait pas marché</strong>
              <span>On a prévenu l'équipe Ferraille. Finalement reçue ?</span>
              <button type="button" class="btn btn-ghost" [disabled]="busy()" (click)="answer('RECEIVED')">✅ Oui, reçue finalement</button>
              <a routerLink="/demandes" class="btn btn-primary">Chercher chez un autre vendeur</a>
            </div>
          }
          @case ('REFUSED') {
            <div class="card card-pad stack status bad">
              <strong>❌ Le vendeur n'a plus cette pièce</strong>
              <span>Publie une demande : les autres vendeurs qui l'ont te contactent.</span>
              <a routerLink="/demandes" class="btn btn-primary">Demander cette pièce</a>
            </div>
          }
          @case ('CANCELLED') {
            <div class="card card-pad stack status">
              <strong>Commande annulée</strong>
              <a [routerLink]="['/piece', v.listingId]" class="btn btn-ghost">Revoir la pièce</a>
            </div>
          }
        }
      }
    </div>
  `,
  styles: [`
    .order { max-width: 560px; margin: 0 auto; display: flex; flex-direction: column; gap: 12px; padding: 16px; }
    .piece { display: flex; gap: 12px; padding: 12px; align-items: center; }
    .piece img { width: 84px; height: 84px; object-fit: cover; border-radius: 10px; flex: none; }
    .gap4 { gap: 4px; } .gap8 { gap: 8px; }
    .row { display: flex; } .grow { flex: 1; }
    .small { font-size: 13px; }
    .status.ok { border-color: var(--primary, #0f7a45); }
    .status.wait { border-color: #e0b400; }
    .status.bad { border-color: #c0392b; }
    .link { align-self: flex-start; background: none; border: 0; padding: 0; color: var(--muted, #667); text-decoration: underline; font-size: 13px; cursor: pointer; }
  `],
})
export class OrderBuyerPage implements OnInit {
  @Input() token = '';

  private readonly api = inject(ApiService);
  private readonly destroyRef = inject(DestroyRef);

  readonly view = signal<PieceOrderView | null>(null);
  readonly error = signal(false);
  readonly busy = signal(false);

  ngOnInit(): void {
    this.load();
    const timer = setInterval(() => {
      if (this.view()?.status === 'NEW') {
        this.load();
      } else if (this.view()) {
        clearInterval(timer);
      }
    }, 20000);
    this.destroyRef.onDestroy(() => clearInterval(timer));
  }

  answer(action: string): void {
    this.busy.set(true);
    this.api.pieceOrderAnswer(this.token, false, action).subscribe({
      next: (v) => { this.view.set(v); this.busy.set(false); },
      error: () => this.busy.set(false),
    });
  }

  modeLabel(mode: OrderMode): string {
    return mode === 'LOUAGE' ? '🚐 Envoi par louage' : mode === 'RETRAIT' ? '📍 Retrait chez le vendeur' : '🚚 Livraison par le vendeur';
  }

  modeHint(mode: OrderMode): string {
    if (mode === 'LOUAGE') {
      return 'Le vendeur met la pièce dans un louage vers ta ville. Paiement conseillé : tu paies avant l’envoi par D17, Flouci ou virement, et le vendeur t’envoie la photo de la pièce et du louage (plaque, heure de départ). À l’arrivée, tu récupères la pièce à la station.';
    }
    if (mode === 'RETRAIT') {
      return 'Passe chez le vendeur pour récupérer la pièce et la vérifier sur place.';
    }
    return 'Le vendeur te livre. Demande-lui les frais et le délai de livraison.';
  }

  wa(v: PieceOrderView): string {
    return whatsappLink(v.sellerPhone ?? '', `Salam, j'ai commandé « ${v.piece} » sur Ferraille. On s'organise pour la remise ?`);
  }

  call(phone: string): string {
    return phoneLink(phone);
  }

  shown(phone: string): string {
    return displayPhone(phone);
  }

  private load(): void {
    this.api.pieceOrder(this.token).subscribe({
      next: (v) => this.view.set(v),
      error: () => this.error.set(true),
    });
  }
}
