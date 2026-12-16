import { PushPromptComponent } from '../shared/push-prompt.component';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { phoneLink, whatsappLink } from '../core/contact';
import { TranslatePipe } from '../core/i18n';
import { InboxMessage, SellerRequest, SiteNotification } from '../core/models';
import { NotifService } from '../core/notif.service';
import { ChatService, ConversationSummary } from '../core/chat';
import { BottomNavComponent } from '../shared/bottom-nav.component';
import { IconComponent } from '../shared/icon.component';

@Component({
  selector: 'fr-messages-page',
  standalone: true,
  imports: [RouterLink, DatePipe, TranslatePipe, IconComponent, BottomNavComponent, PushPromptComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page wide">
      <div class="stack">
        <h1 class="h1">{{ 'Messages' | t }}</h1>
        <span class="muted">Les nouvelles de tes demandes de pièces, les clients qui cherchent une pièce et ceux qui t'écrivent depuis tes annonces.</span>
      </div>
      <fr-push-prompt [forMessages]="true" />
      @if (error()) { <div class="error">{{ error() }}</div> }
      @if (notifications().length > 0) {
        <section class="stack reqs">
          <h2 class="h2">📬 Pour toi</h2>
          @for (n of notifications(); track n.id) {
            <button type="button" class="card card-pad stack req notif" [class.unread]="!n.read" (click)="openNotification(n)">
              <div class="row between wrap">
                <span class="strong">{{ n.title }}</span>
                <span class="muted small">{{ n.createdAt | date: 'd MMM, HH:mm' }}</span>
              </div>
              <span class="small body">{{ n.body }}</span>
              @if (n.url && n.url !== '/messages') { <span class="btn btn-primary">Voir</span> }
            </button>
          }
        </section>
      }
      @if (chats().length > 0) {
        <section class="stack reqs">
          <h2 class="h2">💬 Discussions avec des clients</h2>
          @for (c of chats(); track c.id) {
            <a class="card card-pad stack req" [class.unread]="c.unread" [routerLink]="['/discussion', c.id]">
              <div class="row between wrap">
                <span class="strong">{{ c.buyerName }}</span>
                <span class="muted small">{{ c.lastMessageAt | date: 'd MMM, HH:mm' }}</span>
              </div>
              <span class="small">{{ c.listingTitle }}</span>
              <span class="muted small last">{{ c.lastAuthor === 'SELLER' ? 'Toi : ' : '' }}{{ c.lastBody }}</span>
              @if (c.status === 'SOLD') {
                <span class="tag yes">Vendue ✅</span>
              } @else if (c.unread) {
                <span class="btn btn-primary">Répondre au client</span>
              }
            </a>
          }
        </section>
      }
      @if (requests().length > 0) {
        <section class="stack reqs">
          <h2 class="h2">🔧 Des clients cherchent une pièce</h2>
          @for (r of requests(); track r.token) {
            <a class="card card-pad stack req" [class.unread]="!r.answer" [routerLink]="['/r', r.token]">
              <div class="row between wrap">
                <span class="strong">{{ r.title }}</span>
                <span class="muted small">{{ r.createdAt | date: 'd MMM, HH:mm' }}</span>
              </div>
              @if (r.city) { <span class="muted small">📍 {{ r.city }}</span> }
              @if (r.answer === 'YES') {
                <span class="tag yes">Tu as répondu : je l'ai</span>
              } @else if (r.answer === 'NO') {
                <span class="tag">Tu as répondu : je ne l'ai pas</span>
              } @else {
                <span class="btn btn-primary">Tu l'as ? Réponds au client</span>
              }
            </a>
          }
        </section>
        <h2 class="h2">💬 Messages sur tes annonces</h2>
      }
      @if (loading()) {
        <div class="empty">{{ 'Chargement…' | t }}</div>
      } @else if (messages().length === 0 && requests().length === 0 && chats().length === 0 && notifications().length === 0) {
        <div class="empty card stack">
          <b>Aucun message pour le moment.</b>
          <span>📞 La plupart des clients t'appellent ou t'écrivent directement sur ton <b>WhatsApp</b>, avec le numéro de ton annonce : garde ton téléphone à portée de main.</span>
          <span dir="rtl">📞 أغلب الحرفاء يكلموك مباشرة على الواتساب ولا التليفون. هوني تلقى الميساجات اللي يبعثوهم من السيت.</span>
          <a class="btn btn-ghost" routerLink="/mes-annonces">Voir mes annonces</a>
        </div>
      } @else {
        @for (m of messages(); track m.id) {
          <article class="card card-pad stack msg" [class.unread]="!m.read">
            <div class="row between wrap">
              <span class="strong">{{ m.senderName }}</span>
              <span class="muted small">{{ m.createdAt | date: 'd MMM, HH:mm' }}</span>
            </div>
            <a class="small" [routerLink]="['/piece', m.listingId, m.listingSlug]">{{ m.listingTitle }}</a>
            @if (m.offer !== null) { <span class="offer">💰 Offre : {{ m.offer }} DT</span> }
            <p class="body">{{ m.body }}</p>
            <div class="row actions">
              <a class="btn whatsapp grow" [href]="reply(m)" target="_blank" rel="noopener" (click)="markRead(m)">
                <fr-icon name="chat" [size]="18" />Répondre sur WhatsApp
              </a>
              <a class="btn btn-ghost" [href]="call(m.senderPhone)" (click)="markRead(m)" aria-label="Appeler">
                <fr-icon name="phone" [size]="18" />{{ m.senderPhone }}
              </a>
            </div>
          </article>
        }
      }
    </div>
    <fr-bottom-nav />
  `,
  styles: `
    .empty.stack { gap: 12px; line-height: 1.45; align-items: center; }
    .h1 { font-size: 26px; margin: 0; }
    .h2 { font-size: 18px; margin: 8px 0 0; }
    .offer { align-self: flex-start; font-weight: 700; color: var(--green); background: var(--green-soft); padding: 4px 10px; border-radius: 999px; }
    .reqs { gap: 10px; }
    .req { gap: 6px; color: inherit; text-decoration: none; }
    .req.unread { border-left: 4px solid var(--green); }
    .notif { text-align: left; width: 100%; font: inherit; cursor: pointer; border: 0; }
    .notif .body { white-space: pre-line; }
    .last { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .tag { align-self: flex-start; font-size: 13px; padding: 4px 10px; border-radius: 999px; background: var(--bg-soft, #f1f1f1); }
    .tag.yes { background: var(--green-soft); color: var(--green); font-weight: 600; }
    .msg { gap: 8px; }
    .msg.unread { border-left: 4px solid var(--green); }
    .wrap { flex-wrap: wrap; gap: 6px; }
    .body { margin: 0; white-space: pre-wrap; }
    .actions { gap: 8px; flex-wrap: wrap; }
    .whatsapp { background: #25d366; color: #fff; }
  `,
})
export class MessagesPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly notif = inject(NotifService);
  private readonly chat = inject(ChatService);
  private readonly router = inject(Router);

  readonly notifications = signal<SiteNotification[]>([]);

  readonly chats = signal<ConversationSummary[]>([]);

  readonly messages = signal<InboxMessage[]>([]);
  readonly requests = signal<SellerRequest[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.api.notifications().subscribe({ next: (list) => this.notifications.set(list), error: () => undefined });
    this.chat.mine().subscribe({ next: (list) => this.chats.set(list), error: () => undefined });
    this.api.sellerRequests().subscribe({ next: (list) => this.requests.set(list), error: () => undefined });
    this.api.inbox().subscribe({
      next: (list) => {
        this.messages.set(list);
        this.loading.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
  }

  openNotification(n: SiteNotification): void {
    if (!n.read) {
      this.api.markNotificationRead(n.id).subscribe({
        next: () => {
          this.notifications.update((list) => list.map((x) => (x.id === n.id ? { ...x, read: true } : x)));
          this.notif.messages.update((c) => Math.max(0, c - 1));
        },
        error: () => undefined,
      });
    }
    if (n.url && n.url !== '/messages') {
      if (n.url.startsWith('http')) {
        window.location.href = n.url;
      } else {
        this.router.navigateByUrl(n.url);
      }
    }
  }

  reply(m: InboxMessage): string {
    return whatsappLink(m.senderPhone, `Bonjour ${m.senderName}, je vous réponds à propos de « ${m.listingTitle} » sur Ferraille.`);
  }

  call(phone: string): string {
    return phoneLink(phone);
  }

  markRead(m: InboxMessage): void {
    if (m.read) {
      return;
    }
    this.api.markMessageRead(m.id).subscribe({
      next: () => {
        this.messages.update((list) => list.map((x) => (x.id === m.id ? { ...x, read: true } : x)));
        this.notif.messages.update((n) => Math.max(0, n - 1));
      },
      error: () => undefined,
    });
  }
}
