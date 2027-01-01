import { ChangeDetectionStrategy, Component, Input, OnChanges, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { ApiService } from '../core/api.service';
import { inAppBrowser, phoneLink, whatsappAppLink, whatsappLink } from '../core/contact';
import { MetaPixelService } from '../core/meta-pixel.service';
import { FollowUpService } from '../core/follow-up.service';
import { SuggestedSeller } from '../core/models';

export interface RequestSummary {
  id: number;
  make: string;
  model: string;
  year?: number | null;
  description: string;
}

export interface MatchedListing {
  id: number;
  title: string;
  slug: string;
  price: number | null;
  city: string | null;
  photo: string | null;
  strong: boolean;
}

const MY_REQUESTS_KEY = 'ferraille.myRequests';

export function rememberMyRequest(id: number): void {
  try {
    const ids = myRequestIds().filter((x) => x !== id);
    ids.unshift(id);
    localStorage.setItem(MY_REQUESTS_KEY, JSON.stringify(ids.slice(0, 30)));
  } catch {
    return;
  }
}

export function myRequestIds(): number[] {
  try {
    const raw = JSON.parse(localStorage.getItem(MY_REQUESTS_KEY) ?? '[]');
    return Array.isArray(raw) ? raw.filter((x): x is number => typeof x === 'number') : [];
  } catch {
    return [];
  }
}

@Component({
  selector: 'fr-request-sellers',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (matches().length) {
      <div class="stack box found">
        <span class="lead">🎯 Bonne nouvelle : {{ matches().length }} pièce{{ matches().length > 1 ? 's' : '' }} déjà en ligne pour ta demande</span>
        <span class="small rtl-line">⁧القطعة موجودة! حلّ الإعلان و كلّم البيّاع ديراكت 📲⁩</span>
        @for (m of matches(); track m.id) {
          <a class="match row" [href]="'/piece/' + m.id + '/' + m.slug">
            @if (m.photo) { <img [src]="m.photo" alt="" class="mthumb"> } @else { <span class="mthumb empty">🔧</span> }
            <span class="stack grow who">
              <strong>{{ m.title }}</strong>
              <span class="muted small">{{ m.price !== null ? m.price + ' DT' : 'Prix à discuter' }}@if (m.city) { · {{ m.city }} }</span>
            </span>
            <span class="go">›</span>
          </a>
        }
      </div>
    }
    @if (loading()) {
      <span class="muted small">Recherche des vendeurs…</span>
    } @else if (sellers().length) {
      <div class="stack box">
        <span class="lead">📞 Contacte directement ces vendeurs {{ request.make }}</span>
        <span class="muted small">Ils ont des pièces pour ta marque. Un message WhatsApp suffit : ta demande est déjà écrite.</span>
        @for (s of sellers(); track s.sellerId) {
          <div class="seller row">
            <span class="stack grow who">
              <strong>{{ s.name }}@if (s.verified) { ✔ }</strong>
              <span class="muted small">@if (s.city) { {{ s.city }} · }@if (s.matching) { {{ s.matching }} pièce{{ s.matching > 1 ? 's' : '' }} {{ request.make }} } @else { {{ s.listings }} annonce{{ s.listings > 1 ? 's' : '' }} }</span>
            </span>
            @if (s.whatsapp || s.phone) {
              <a class="btn wa" [href]="wa(s)" [attr.target]="inApp ? null : '_blank'" rel="noopener" (click)="track(s, 'whatsapp')">WhatsApp</a>
            }
            @if (s.phone || s.whatsapp) {
              <a class="btn btn-ghost call" [href]="tel(s)" (click)="track(s, 'appel')" aria-label="Appeler">📞</a>
            }
          </div>
        }
      </div>
    }
  `,
  styles: `
    .rtl-line { direction: rtl; text-align: right; font-weight: 600; }
    .found { background: #fff8e6; border-color: #f1d58a; margin-bottom: 8px; }
    .found .lead { color: #7a4f00; }
    .match { gap: 10px; align-items: center; text-decoration: none; color: inherit; padding-top: 8px; border-top: 1px solid #f1e3b8; }
    .mthumb { width: 52px; height: 52px; border-radius: 10px; object-fit: cover; flex-shrink: 0; background: #fff; }
    .mthumb.empty { display: flex; align-items: center; justify-content: center; font-size: 22px; }
    .go { font-size: 22px; color: #7a4f00; }
    .box { gap: 8px; background: #f6faf7; border: 1px solid #d5ecdd; border-radius: 12px; padding: 12px; }
    .lead { font-weight: 700; color: #0f7a45; }
    .seller { gap: 8px; align-items: center; padding-top: 8px; border-top: 1px solid #e3efe7; }
    .who { min-width: 0; gap: 2px; }
    .wa { background: #25d366; color: #fff; border: 0; height: 38px; padding: 0 14px; font-size: 14px; flex-shrink: 0; }
    .call { width: 42px; height: 38px; padding: 0; flex-shrink: 0; }
  `,
})
export class RequestSellersComponent implements OnChanges {
  private readonly api = inject(ApiService);
  private readonly http = inject(HttpClient);
  private readonly pixel = inject(MetaPixelService);
  private readonly followUps = inject(FollowUpService);

  @Input({ required: true }) request!: RequestSummary;

  readonly inApp = inAppBrowser();
  readonly sellers = signal<SuggestedSeller[]>([]);
  readonly loading = signal(true);
  readonly matches = signal<MatchedListing[]>([]);

  ngOnChanges(): void {
    this.loading.set(true);
    this.http.get<MatchedListing[]>(`/api/requests/${this.request.id}/matches`).subscribe({
      next: (m) => this.matches.set(m),
      error: () => this.matches.set([]),
    });
    this.api.requestSellers(this.request.id).subscribe({
      next: (s) => {
        this.sellers.set(s);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  wa(s: SuggestedSeller): string {
    const r = this.request;
    const car = `${r.make} ${r.model}${r.year ? ' ' + r.year : ''}`;
    const text = `Bonjour ${s.name}, je cherche une pièce pour ${car} : ${r.description}. Vous l'avez ? (vu sur Ferraille)`;
    return this.inApp ? whatsappAppLink(s.whatsapp || s.phone || '', text) : whatsappLink(s.whatsapp || s.phone || '', text);
  }

  tel(s: SuggestedSeller): string {
    return phoneLink(s.phone || s.whatsapp || '');
  }

  track(s: SuggestedSeller, channel: 'whatsapp' | 'appel'): void {
    this.api.recordSellerContact(this.request.id, s.sellerId, channel).subscribe({ error: () => undefined });
    this.pixel.contact(channel);
    const r = this.request;
    this.followUps.remember({
      sellerId: s.sellerId,
      requestId: r.id,
      title: `${r.make} ${r.model} : ${r.description}`,
      seller: s.name,
      channel,
    });
  }
}
