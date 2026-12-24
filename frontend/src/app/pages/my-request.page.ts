import { PhotoDirective } from '../shared/photo.directive';
import { ChangeDetectionStrategy, Component, Input, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { MetaPixelService } from '../core/meta-pixel.service';
import { DinarPipe } from '../core/dinar.pipe';
import { MyRequest, RequestOffer } from '../core/models';
import { inAppBrowser, phoneLink, whatsappAppLink, whatsappLink } from '../core/contact';
import { forgetFollowedRequest, rememberFollowedRequest } from '../core/my-requests';
import { IconComponent } from '../shared/icon.component';

@Component({
  selector: 'fr-my-request-page',
  standalone: true,
  imports: [DatePipe, RouterLink, DinarPipe, IconComponent, PhotoDirective],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page narrow">
      @if (error()) {
        <div class="card card-pad stack gap8">
          <span class="h2">Lien introuvable</span>
          <span class="muted">Ce lien de suivi n'existe pas ou a été mal copié.</span>
          <a routerLink="/demandes" class="btn btn-primary">Faire une demande</a>
        </div>
      } @else {
      @if (request(); as r) {
        <div class="stack gap16">
          <div class="card card-pad stack gap8 head">
            <span class="kicker">📌 Ma demande</span>
            <span class="h2">{{ r.description }}</span>
            <span class="muted">{{ r.make }} {{ r.model }}{{ r.year ? ' · ' + r.year : '' }}{{ r.city ? ' · ' + r.city : '' }}</span>
            <span class="muted small">Envoyée le {{ r.createdAt | date: "d MMM 'à' HH:mm" }}</span>
            @if (r.status === 'CLOSED') {
              <span class="pill closed">✅ Demande fermée</span>
            } @else {
              <div class="progress rtl">
                📤 وصلت لـ <b>{{ r.sent }}</b> بيّاع · <b>{{ r.answered }}</b> جاوبو
                <span class="fr">Envoyée à {{ r.sent }} vendeurs · {{ r.answered }} ont répondu</span>
              </div>
            }
          </div>

          @if (r.offers.length) {
            <div class="stack gap8">
              <span class="h3 rtl">✅ {{ r.offers.length === 1 ? 'بيّاع عندو القطعة' : r.offers.length + ' بيّاعة عندهم القطعة' }}</span>
              @for (o of r.offers; track o.sellerId) {
                <div class="card card-pad stack gap8 offer">
                  <div class="row between">
                    <span class="stack">
                      <span class="name">{{ o.sellerName }} @if (o.verified) { <span class="verified">✔</span> }</span>
                      <span class="muted small">{{ o.city || 'Tunisie' }}@if (o.answeredAt) { · a répondu le {{ o.answeredAt | date: "d MMM 'à' HH:mm" }} }</span>
                    </span>
                    @if (o.price) { <span class="price">{{ o.price | dinar }}</span> }
                  </div>
                  @if (o.note) { <span class="note">« {{ o.note }} »</span> }
                  <div class="row gap8 actions">
                    @if (o.whatsapp || o.phone) {
                      <a class="btn wa grow" [href]="waLink(o, r)" [attr.target]="inApp ? null : '_blank'" rel="noopener"
                         (click)="contacted(o, 'whatsapp')">WhatsApp</a>
                    }
                    @if (o.phone || o.whatsapp) {
                      <a class="btn btn-ghost grow" [href]="callLink(o)" (click)="contacted(o, 'appel')">📞 Appeler</a>
                    }
                  </div>
                  <button type="button" class="link-btn small rtl unreachable" [disabled]="sending()" (click)="unreachable(o)">
                    📵 ما نجمتش نكلّمو · Je n'arrive pas à le joindre
                  </button>
                  <div class="stack gap8 rate">
                    @if (reviewed()[o.sellerId]) {
                      <span class="small strong rtl">🙏 يعطيك الصحة على التقييم !</span>
                    } @else {
                      <span class="small strong rtl">⭐ كلّمت البيّاع ؟ قيّمو باش تعاون الحرفاء الأخرين</span>
                      <div class="row gap8 stars">
                        @for (n of [1, 2, 3, 4, 5]; track n) {
                          <button type="button" class="star" [class.on]="(ratings()[o.sellerId] || 0) >= n"
                                  [attr.aria-label]="n + ' étoile(s)'" (click)="setRating(o.sellerId, n)">★</button>
                        }
                      </div>
                      @if (ratings()[o.sellerId]) {
                        <input class="input" maxlength="500" placeholder="Un mot sur le vendeur (facultatif)"
                               [value]="comments()[o.sellerId] || ''" (input)="setComment(o.sellerId, $any($event.target).value)">
                        <button type="button" class="btn btn-primary" [disabled]="sending()" (click)="sendReview(o.sellerId)">Envoyer mon avis</button>
                      }
                    }
                  </div>
                </div>
              }
            </div>
          } @else if (r.status === 'OPEN') {
            <div class="card card-pad stack gap8 wait rtl">
              <span class="h3">⏳ مازال حد ما قال «عندي»</span>
              <span>البيّاعة وصلهم طلبك. ارجع لهذي الصفحة بعد شوية، تتبدّل وحدها.</span>
              <span class="fr muted small">Les vendeurs ont reçu ta demande. Reviens sur cette page un peu plus tard, elle se met à jour toute seule. Dès qu'une pièce correspondante est publiée sur le site, elle s'affiche aussi ici.</span>
            </div>
          }

          @if (r.listings?.length) {
            <div class="stack gap8">
              <span class="h3 rtl">🔔 قطايع تنجّم تنفعك، منشورة على Ferraille</span>
              <span class="muted small">Pièces publiées sur le site qui correspondent à ta demande.</span>
              @for (m of r.listings; track m.id) {
                <a class="card row gap8 match" [routerLink]="['/piece', m.id, m.slug]">
                  @if (m.photo) { <img [frPhoto]="m.photo" variant="t" alt="" class="mthumb"> }
                  <span class="stack grow">
                    <span class="strong">{{ m.title }}</span>
                    <span class="muted small">{{ m.city || 'Tunisie' }}</span>
                  </span>
                  <span class="price">{{ m.price | dinar }}</span>
                </a>
              }
            </div>
          }

          <div class="card card-pad stack gap8 keep">
            <span class="strong">📲 Garde cette page</span>
            <span class="muted small">Ajoute-la à l'écran d'accueil de ton téléphone (menu du navigateur, puis « Ajouter à l'écran d'accueil »), ou copie le lien pour revenir quand tu veux.</span>
            <button type="button" class="btn btn-ghost" (click)="copy()">{{ copied() ? '✅ Lien copié' : 'Copier le lien de ma demande' }}</button>
          </div>

          @if (r.status === 'OPEN') {
            <button type="button" class="btn btn-lime" [disabled]="closing()" (click)="close()">✅ J'ai trouvé ma pièce, fermer la demande</button>
          }
          <a routerLink="/" class="link center">Voir toutes les pièces</a>
        </div>
      } @else {
        <div class="empty">Chargement de ta demande…</div>
      }
      }
    </div>
  `,
  styles: [`
    .match { padding: 10px; align-items: center; color: var(--ink); font-weight: 400; }
    .mthumb { width: 56px; height: 56px; border-radius: 10px; object-fit: cover; flex-shrink: 0; }
    .head .kicker { font-weight: 800; color: var(--green, #0e7a55); }
    .rtl { direction: rtl; text-align: right; }
    .progress { background: #eef6e6; border-radius: 14px; padding: 12px 14px; font-weight: 700; }
    .progress .fr, .wait .fr { display: block; direction: ltr; text-align: left; font-weight: 500; margin-top: 4px; }
    .pill.closed { align-self: flex-start; background: #e6e9e7; border-radius: 12px; padding: 6px 12px; font-weight: 700; }
    .offer .name { font-weight: 800; font-size: 1.05rem; }
    .offer .verified { color: #0e7a55; }
    .offer .price { font-weight: 900; font-size: 1.15rem; }
    .offer .note { font-style: italic; }
    .offer .unreachable { align-self: flex-start; background: none; border: 0; padding: 0; color: #8a5a00; text-decoration: underline; cursor: pointer; }
    .actions .grow { flex: 1; text-align: center; }
    .wa { background: #25a35a; color: #fff; border: none; font-weight: 800; }
    .wait { background: #fffbe8; }
    .rate { border-top: 1px solid var(--line-soft); padding-top: 10px; }
    .star { background: none; border: none; font-size: 30px; line-height: 1; color: #d6d6d6; cursor: pointer; padding: 0 2px; }
    .star.on { color: #f5b301; }
    .center { text-align: center; }
  `],
})
export class MyRequestPage implements OnInit, OnDestroy {
  @Input() token = '';

  private readonly api = inject(ApiService);
  private readonly pixel = inject(MetaPixelService);
  readonly inApp = inAppBrowser();
  readonly request = signal<MyRequest | null>(null);
  readonly error = signal(false);
  readonly closing = signal(false);
  readonly copied = signal(false);
  readonly ratings = signal<Record<number, number>>({});
  readonly comments = signal<Record<number, string>>({});
  readonly reviewed = signal<Record<number, boolean>>({});
  readonly sending = signal(false);
  private timer?: ReturnType<typeof setInterval>;

  ngOnInit(): void {
    this.load();
    this.timer = setInterval(() => this.load(), 60_000);
  }

  ngOnDestroy(): void {
    if (this.timer) {
      clearInterval(this.timer);
    }
  }

  waLink(o: RequestOffer, r: MyRequest): string {
    const text = `Bonjour, vous avez répondu sur Ferraille avoir la pièce que je cherche : ${r.description} (${r.make} ${r.model}). Elle est toujours disponible ?`;
    const number = o.whatsapp || o.phone || '';
    return this.inApp ? whatsappAppLink(number, text) : whatsappLink(number, text);
  }

  callLink(o: RequestOffer): string {
    return phoneLink(o.phone || o.whatsapp || '');
  }

  contacted(o: RequestOffer, channel: 'whatsapp' | 'appel'): void {
    this.api.myRequestContact(this.token, o.sellerId, channel).subscribe({ error: () => undefined });
    this.pixel.contact(channel);
  }

  unreachable(o: RequestOffer): void {
    if (typeof confirm !== 'undefined' && !confirm('ما نجمتش تكلّم ' + o.sellerName + ' ؟ نخبّيوه من طلبك ونبعثوه لبيّاعة أخرين.')) {
      return;
    }
    this.sending.set(true);
    this.api.unreachableFromMyRequest(this.token, o.sellerId).subscribe({
      next: () => {
        this.sending.set(false);
        this.load();
      },
      error: () => this.sending.set(false),
    });
  }

  setRating(sellerId: number, n: number): void {
    this.ratings.update((r) => ({ ...r, [sellerId]: n }));
  }

  setComment(sellerId: number, text: string): void {
    this.comments.update((c) => ({ ...c, [sellerId]: text }));
  }

  sendReview(sellerId: number): void {
    const rating = this.ratings()[sellerId];
    if (!rating) {
      return;
    }
    this.sending.set(true);
    this.api.reviewFromMyRequest(this.token, sellerId, rating, this.comments()[sellerId] || '').subscribe({
      next: () => {
        this.reviewed.update((r) => ({ ...r, [sellerId]: true }));
        this.sending.set(false);
      },
      error: () => this.sending.set(false),
    });
  }

  copy(): void {
    const url = typeof location !== 'undefined' ? location.href : '';
    navigator.clipboard?.writeText(url).then(
      () => this.copied.set(true),
      () => undefined,
    );
  }

  close(): void {
    this.closing.set(true);
    this.api.closeMyRequest(this.token).subscribe({
      next: () => {
        this.closing.set(false);
        forgetFollowedRequest(this.token);
        this.load();
      },
      error: () => this.closing.set(false),
    });
  }

  private load(): void {
    this.api.myRequest(this.token).subscribe({
      next: (r) => {
        this.request.set(r);
        if (r.status === 'OPEN') {
          rememberFollowedRequest(this.token, `${r.description} · ${r.make} ${r.model}`);
        }
      },
      error: () => {
        if (!this.request()) {
          this.error.set(true);
        }
      },
    });
  }
}
