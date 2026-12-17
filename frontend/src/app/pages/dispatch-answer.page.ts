import { ChangeDetectionStrategy, Component, Input, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { PushService } from '../core/push.service';
import { PushPromptComponent } from '../shared/push-prompt.component';
import { ApiService, errorMessage } from '../core/api.service';
import { phoneLink, whatsappLink } from '../core/contact';
import { categoryMeta } from '../core/labels';
import { DispatchView } from '../core/models';

@Component({
  selector: 'fr-dispatch-answer-page',
  standalone: true,
  imports: [FormsModule, RouterLink, DatePipe, PushPromptComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page answer">
      @if (loadError()) {
        <div class="card card-pad stack">
          <h1 class="h1">Lien invalide</h1>
          <span class="muted">Cette demande n'existe plus ou le lien est incomplet.</span>
          <a routerLink="/demandes" class="btn btn-primary">Voir les demandes</a>
        </div>
      }
      @if (view(); as v) {
        <div class="stack head">
          <span class="brand"><span class="mark">F</span>Ferraille</span>
          <span class="muted">Bonjour {{ v.sellerName }}, un client cherche cette pièce :</span>
        </div>

        <div class="card card-pad stack req">
          <span class="veh">{{ v.request.make }} {{ v.request.model }}{{ v.request.year ? ' · ' + v.request.year : '' }}</span>
          @if (v.request.category) { <span class="chip">{{ catLabel(v.request.category) }}</span> }
          <p class="desc">{{ v.request.description }}</p>
          @if (v.request.vin) { <span class="vin">VIN : <strong>{{ v.request.vin }}</strong></span> }
          @if (v.request.photoUrl) { <img class="req-photo" [src]="v.request.photoUrl" alt="Photo envoyée par le client" loading="lazy"> }
          <span class="muted small">{{ v.request.city || 'Tunisie' }} · demandée le {{ v.request.createdAt | date: 'd MMM, HH:mm' }}</span>
        </div>

        @if (v.request.status !== 'OPEN' && !v.answer) {
          <div class="card card-pad muted">Cette demande est fermée : le client a trouvé sa pièce.</div>
        } @else if (v.answer === 'YES' && v.buyer) {
          <div class="card card-pad stack ok">
            <strong class="big">Merci ! Contactez le client maintenant 👇</strong>
            <span>{{ v.buyer.name }}{{ v.price ? ' · votre prix : ' + v.price + ' DT' : '' }}</span>
            @if (v.buyer.whatsapp || v.buyer.phone) {
              <a class="btn wa btn-block" [href]="wa(v)" target="_blank" rel="noopener">Écrire au client sur WhatsApp</a>
            }
            @if (v.buyer.phone) { <a class="btn btn-ghost btn-block" [href]="call(v.buyer.phone)">Appeler {{ v.buyer.phone }}</a> }
            <span class="muted small">Votre réponse est aussi affichée au client sur Ferraille.</span>
          </div>
        } @else if (v.answer === 'NO') {
          <div class="card card-pad stack">
            <span>Merci pour votre réponse. On vous enverra les prochaines demandes pour vos marques.</span>
            <button type="button" class="btn btn-ghost" (click)="reset()">Finalement, j'ai la pièce</button>
          </div>
        } @else {
          <form class="stack gap12" (ngSubmit)="send(true)">
            <div class="field">
              <label for="aprice">Votre prix (DT), facultatif</label>
              <input id="aprice" class="input" type="number" inputmode="numeric" min="0" [(ngModel)]="price" name="price">
            </div>
            <div class="field">
              <label for="anote">Précision, facultatif</label>
              <input id="anote" class="input" [(ngModel)]="note" name="note" maxlength="300" placeholder="Ex. : origine, testée, côté gauche">
            </div>
            @if (error()) { <div class="error">{{ error() }}</div> }
            <button type="submit" class="btn btn-primary btn-block big-btn" [disabled]="busy()">✅ J'ai cette pièce</button>
            <button type="button" class="btn btn-ghost btn-block" [disabled]="busy()" (click)="send(false)">Je ne l'ai pas</button>
          </form>
        }
        @if (v.answer) {
          <fr-push-prompt [dispatchToken]="token" [showOn]="true" />
        }
        <a class="muted small center" routerLink="/">ferraille-tn.com · pièces auto d'occasion en Tunisie</a>
      } @else if (!loadError()) {
        <div class="empty">Chargement…</div>
      }
    </div>
  `,
  styles: `
    .vin { font-family: ui-monospace, monospace; letter-spacing: .5px; }
    .req-photo { width: 100%; max-height: 320px; object-fit: contain; border-radius: 12px; background: var(--surface-2, #f3f4f2); }
    .answer { padding-bottom: 60px; max-width: 560px; }
    .head { gap: 6px; margin-bottom: 10px; }
    .brand { display: inline-flex; align-items: center; gap: 8px; font-weight: 800; }
    .mark { width: 28px; height: 28px; border-radius: 8px; background: #c6f36b; display: inline-flex; align-items: center; justify-content: center; color: var(--forest); }
    .h1 { font-size: 24px; margin: 0; }
    .req { gap: 8px; margin-bottom: 14px; }
    .veh { font-size: 22px; font-weight: 800; }
    .desc { margin: 0; font-size: 17px; white-space: pre-wrap; }
    .gap12 { gap: 12px; }
    .big-btn { height: 54px; font-size: 17px; }
    .ok { gap: 10px; }
    .big { font-size: 18px; }
    .wa { background: #25d366; color: #fff; }
    .center { text-align: center; margin-top: 20px; display: block; }
  `,
})
export class DispatchAnswerPage implements OnInit {
  @Input() token = '';

  private readonly api = inject(ApiService);
  private readonly push = inject(PushService);

  readonly view = signal<DispatchView | null>(null);
  readonly loadError = signal(false);
  readonly busy = signal(false);
  readonly error = signal<string | null>(null);
  price: number | null = null;
  note = '';

  ngOnInit(): void {
    this.api.dispatchView(this.token).subscribe({
      next: (v) => this.view.set(v),
      error: () => this.loadError.set(true),
    });
  }

  send(available: boolean): void {
    this.push.askPermission();
    this.busy.set(true);
    this.error.set(null);
    this.api.dispatchAnswer(this.token, { available, price: available ? this.price : null, note: available ? this.note : '' }).subscribe({
      next: (v) => {
        this.busy.set(false);
        this.view.set(v);
        void this.push.enableIfAllowed({ dispatchToken: this.token });
      },
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }

  reset(): void {
    this.view.update((v) => (v ? { ...v, answer: null } : v));
  }

  catLabel(c: string): string {
    return categoryMeta(c as never).label;
  }

  wa(v: DispatchView): string {
    const r = v.request;
    const text = `Bonjour ${v.buyer?.name ?? ''}, c'est ${v.sellerName} (via Ferraille). J'ai la pièce que vous cherchez pour ${r.make} ${r.model}${v.price ? ', à ' + v.price + ' DT' : ''}.`;
    return whatsappLink(v.buyer?.whatsapp || v.buyer?.phone || '', text);
  }

  call(phone: string): string {
    return phoneLink(phone);
  }
}
