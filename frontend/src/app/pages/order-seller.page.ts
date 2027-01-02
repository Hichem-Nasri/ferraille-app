import { ChangeDetectionStrategy, Component, Input, OnInit, inject, signal } from '@angular/core';
import { ApiService } from '../core/api.service';
import { displayPhone, phoneLink, whatsappLink } from '../core/contact';
import { OrderMode, PieceOrderView } from '../core/models';

@Component({
  selector: 'fr-order-seller-page',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page order" dir="rtl" lang="ar">
      @if (error()) {
        <div class="card card-pad stack">
          <h1 class="h1">الطلبية هذي ما عادش موجودة</h1>
        </div>
      }
      @if (view(); as v) {
        <div class="card card-pad stack gap4">
          <span class="brand" dir="ltr"><span class="mark">F</span>Ferraille</span>
          <h1 class="h1">🛒 طلبية جديدة</h1>
        </div>
        <div class="card piece">
          @if (v.photo) { <img [src]="v.photo" alt="" /> }
          <div class="stack gap4">
            <strong dir="auto">{{ v.piece }}</strong>
            @if (v.price) { <span class="small muted">{{ v.price }} DT</span> }
          </div>
        </div>
        <div class="card card-pad stack gap4">
          <span>👤 الحريف: <b dir="auto">{{ v.buyerName }}</b></span>
          <span>📍 من: <b dir="auto">{{ v.city }}</b></span>
          <span>📦 يحب: <b>{{ modeLabel(v.mode) }}</b></span>
          @if (v.note) { <span>📝 <span dir="auto">{{ v.note }}</span></span> }
        </div>

        @switch (v.status) {
          @case ('NEW') {
            <div class="card card-pad stack gap8">
              <strong>القطعة مازالت عندك؟</strong>
              <button type="button" class="btn btn-primary btn-block" [disabled]="busy()" (click)="send('ACCEPT', v.mode)">✅ نقبل · {{ modeLabel(v.mode) }}</button>
              @if (v.mode === 'LIVRAISON') {
                <span class="small muted">ما توصّلش؟ اقترح حل آخر على الحريف:</span>
              }
              @for (m of others(v.mode); track m) {
                <button type="button" class="btn btn-ghost btn-block" [disabled]="busy()" (click)="send('ACCEPT', m)">✅ نقبل · {{ modeLabel(m) }}</button>
              }
              <button type="button" class="btn btn-ghost btn-block danger" [disabled]="busy()" (click)="send('SOLD', null)">❌ تباعت، ما عادش عندي</button>
              <span class="small muted">كي تقبل، نعطيوك رقم الحريف و نبعثولو رقمك باش تتفاهمو.</span>
            </div>
          }
          @case ('ACCEPTED') {
            <div class="card card-pad stack gap8 ok">
              <strong>✅ قبلت الطلبية · {{ modeLabel(v.finalMode || v.mode) }}</strong>
              <span class="small">{{ modeHint(v.finalMode || v.mode) }}</span>
              @if (v.buyerPhone) {
                <div class="row gap8">
                  <a class="btn btn-primary grow" [href]="wa(v)" target="_blank" rel="noopener">WhatsApp الحريف</a>
                  <a class="btn btn-ghost grow" [href]="call(v.buyerPhone)" dir="ltr">{{ shown(v.buyerPhone) }}</a>
                </div>
              }
              <button type="button" class="link" [disabled]="busy()" (click)="send('REFUSE', null)">ما نجمتش نكمّل الطلبية</button>
            </div>
          }
          @case ('DONE') {
            <div class="card card-pad stack ok"><strong>🎉 الحريف أكّد اللي وصلتو القطعة. مبروك البيعة!</strong></div>
          }
          @case ('REFUSED') {
            <div class="card card-pad stack"><strong>سجّلنا اللي القطعة ما عادش عندك. شكرا 🙏</strong></div>
          }
          @case ('CANCELLED') {
            <div class="card card-pad stack"><strong>الحريف بطّل الطلبية.</strong></div>
          }
          @case ('NOT_DONE') {
            <div class="card card-pad stack"><strong>الحريف قال اللي ما وصلتوش القطعة. كلّمو باش تتفاهمو.</strong></div>
          }
        }
        <span class="small muted center">فريق Ferraille</span>
      }
    </div>
  `,
  styles: [`
    .order { max-width: 560px; margin: 0 auto; display: flex; flex-direction: column; gap: 12px; padding: 16px; }
    .brand { display: inline-flex; align-items: center; gap: 8px; font-weight: 700; }
    .mark { display: inline-grid; place-items: center; width: 28px; height: 28px; border-radius: 8px; background: var(--primary, #0f7a45); color: #fff; }
    .piece { display: flex; gap: 12px; padding: 12px; align-items: center; }
    .piece img { width: 84px; height: 84px; object-fit: cover; border-radius: 10px; flex: none; }
    .gap4 { gap: 4px; } .gap8 { gap: 8px; }
    .row { display: flex; } .grow { flex: 1; }
    .small { font-size: 13px; }
    .center { text-align: center; }
    .ok { border-color: var(--primary, #0f7a45); }
    .danger { color: #c0392b; }
    .link { align-self: flex-start; background: none; border: 0; padding: 0; color: var(--muted, #667); text-decoration: underline; font-size: 13px; cursor: pointer; }
  `],
})
export class OrderSellerPage implements OnInit {
  @Input() token = '';

  private readonly api = inject(ApiService);

  readonly view = signal<PieceOrderView | null>(null);
  readonly error = signal(false);
  readonly busy = signal(false);

  ngOnInit(): void {
    this.api.pieceOrder(this.token, true).subscribe({
      next: (v) => this.view.set(v),
      error: () => this.error.set(true),
    });
  }

  send(action: string, mode: OrderMode | null): void {
    this.busy.set(true);
    this.api.pieceOrderAnswer(this.token, true, action, mode).subscribe({
      next: (v) => { this.view.set(v); this.busy.set(false); },
      error: () => this.busy.set(false),
    });
  }

  others(mode: OrderMode): OrderMode[] {
    return (['LIVRAISON', 'LOUAGE', 'RETRAIT'] as OrderMode[]).filter((m) => m !== mode);
  }

  modeLabel(mode: OrderMode): string {
    return mode === 'LOUAGE' ? '🚐 نبعثها في لواج' : mode === 'RETRAIT' ? '📍 يجي ياخذها' : '🚚 نوصّلها';
  }

  modeHint(mode: OrderMode): string {
    if (mode === 'LOUAGE') {
      return 'الخلاص قبل ما تبعث: الحريف يخلّصك بـ D17 ولا Flouci ولا virement. بعد ما يوصلك الفلوس، حطّ القطعة في لواج ماشي لولايتو و ابعثلو تصويرة القطعة و نومرو اللواج و وقت الخروج.';
    }
    if (mode === 'RETRAIT') {
      return 'الحريف باش يجي ياخذ القطعة. اتفاهمو على الوقت و العنوان.';
    }
    return 'وصّل القطعة للحريف. اتفاهمو على مصاريف التوصيل و الوقت.';
  }

  wa(v: PieceOrderView): string {
    return whatsappLink(v.buyerPhone ?? '', `عسلامة، معاك بيّاع «${v.piece}» من Ferraille. قبلت الطلبية متاعك، نتفاهمو على التسليم؟`);
  }

  call(phone: string): string {
    return phoneLink(phone);
  }

  shown(phone: string): string {
    return displayPhone(phone);
  }
}
