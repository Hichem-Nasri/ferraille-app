import { ChangeDetectionStrategy, Component, ElementRef, OnDestroy, OnInit, ViewChild, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { errorMessage } from '../core/api.service';
import { ChatMessage, ChatService, ConversationView } from '../core/chat';
import { PhotoDirective } from '../shared/photo.directive';

const POLL_MS = 4000;

@Component({
  selector: 'fr-discussion-page',
  standalone: true,
  imports: [DatePipe, FormsModule, RouterLink, PhotoDirective],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="chat-page">
      @if (error()) {
        <div class="page"><div class="error">{{ error() }}</div><a routerLink="/">Retour à l'accueil</a></div>
      } @else if (conv(); as c) {
        <header class="head">
          <a class="listing" [routerLink]="['/piece', c.listingId, c.listingSlug]">
            @if (c.photo) {
              <img [frPhoto]="c.photo" alt="" class="thumb">
            } @else {
              <span class="thumb empty">🔧</span>
            }
            <span class="info">
              <span class="who">{{ c.role === 'BUYER' ? c.sellerName : c.buyerName }}</span>
              <span class="what">{{ c.listingTitle }}{{ c.price !== null ? ' · ' + c.price + ' DT' : '' }}</span>
            </span>
          </a>
          @if (c.status === 'SOLD') { <span class="sold-tag">Vendue</span> }
        </header>

        @if (c.role === 'SELLER' && c.buyerPhone) {
          <div class="hint">📞 Le client : <a [href]="'tel:+' + c.buyerPhone">+{{ c.buyerPhone }}</a></div>
        }
        @if (c.role === 'ADMIN') {
          <div class="hint">👀 Tu lis cette discussion en tant qu'équipe Ferraille. Tes messages apparaissent signés « Ferraille ».</div>
        }

        <main class="thread" #thread>
          @for (m of c.messages; track m.id) {
            @if (m.author === 'SYSTEM') {
              <div class="system">{{ m.body }}</div>
            } @else {
              <div class="bubble" [class.mine]="isMine(m)" [class.team]="m.author === 'TEAM'">
                @if (m.author === 'TEAM') { <span class="sign">Ferraille</span> }
                <span class="text">{{ m.body }}</span>
                <span class="time">{{ m.createdAt | date: 'HH:mm' }}</span>
              </div>
            }
          }
          @if (waiting()) {
            <div class="system soft">Le vendeur est prévenu. Garde cette page : sa réponse s'affichera ici.</div>
          }
        </main>

        <footer class="composer">
          @if (c.status === 'OPEN' && c.role !== 'ADMIN') {
            <div class="chips">
              @for (q of quick(); track q) {
                <button type="button" class="chip" (click)="useQuick(q)">{{ q }}</button>
              }
            </div>
          }
          @if (sendError()) { <div class="error small">{{ sendError() }}</div> }
          <form class="row-in" (ngSubmit)="send()">
            <textarea class="input" name="draft" [(ngModel)]="draft" rows="1" maxlength="1000" placeholder="Écris ton message…" (keydown.enter)="onEnter($event)"></textarea>
            <button type="submit" class="send" [disabled]="sending() || !draft.trim()" aria-label="Envoyer">➤</button>
          </form>
          @if (canConfirm()) {
            <button type="button" class="confirm" (click)="confirmSold()">
              {{ c.role === 'SELLER' ? '✅ Vendue à ce client' : '🤝 J’ai acheté la pièce' }}
            </button>
          }
        </footer>
      } @else {
        <div class="page"><div class="empty">Chargement…</div></div>
      }
    </div>
  `,
  styles: `
    :host { display: block; }
    .chat-page { display: flex; flex-direction: column; height: 100dvh; max-width: 720px; margin: 0 auto; background: #efeae2; }
    @media (min-width: 900px) { .chat-page { height: calc(100dvh - 72px); } }
    .head { display: flex; align-items: center; gap: 10px; padding: 10px 14px; background: var(--green, #0e3b2e); color: #fff; flex-shrink: 0; }
    .listing { display: flex; align-items: center; gap: 10px; color: inherit; text-decoration: none; flex: 1; min-width: 0; }
    .thumb { width: 46px; height: 46px; border-radius: 10px; object-fit: cover; flex-shrink: 0; background: #fff; }
    .thumb.empty { display: flex; align-items: center; justify-content: center; font-size: 22px; }
    .info { display: flex; flex-direction: column; min-width: 0; }
    .who { font-weight: 800; font-size: 16px; }
    .what { font-size: 13px; opacity: .85; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .sold-tag { background: #c6f36b; color: #0e3b2e; font-weight: 800; font-size: 12px; padding: 4px 10px; border-radius: 999px; }
    .hint { background: #fff8e6; border-bottom: 1px solid #f1d58a; padding: 8px 14px; font-size: 14px; flex-shrink: 0; }
    .thread { flex: 1; overflow-y: auto; padding: 14px; display: flex; flex-direction: column; gap: 8px; }
    .bubble { max-width: 82%; align-self: flex-start; background: #fff; border-radius: 14px 14px 14px 4px; padding: 8px 12px 6px; display: flex; flex-direction: column; box-shadow: 0 1px 1px rgba(0,0,0,.06); }
    .bubble.mine { align-self: flex-end; background: #d9fdd3; border-radius: 14px 14px 4px 14px; }
    .bubble.team { border: 1.5px solid #c6f36b; }
    .sign { font-size: 12px; font-weight: 800; color: #0e3b2e; }
    .text { white-space: pre-wrap; word-break: break-word; font-size: 15px; }
    .time { align-self: flex-end; font-size: 11px; color: #667781; margin-top: 2px; }
    .system { align-self: center; background: #fff3c4; color: #54420b; font-size: 13px; padding: 6px 12px; border-radius: 10px; text-align: center; max-width: 90%; }
    .system.soft { background: #e1f3fb; color: #24576a; }
    .composer { flex-shrink: 0; background: #f0f2f5; padding: 8px 10px calc(8px + env(safe-area-inset-bottom)); display: flex; flex-direction: column; gap: 6px; }
    .chips { display: flex; gap: 6px; overflow-x: auto; scrollbar-width: none; }
    .chip { flex-shrink: 0; border: 1px solid #c9d1cc; background: #fff; border-radius: 999px; padding: 6px 12px; font-size: 14px; cursor: pointer; }
    .row-in { display: flex; gap: 8px; align-items: flex-end; }
    .row-in .input { flex: 1; resize: none; min-height: 44px; max-height: 120px; border-radius: 22px; padding: 10px 14px; }
    .send { width: 46px; height: 46px; border-radius: 50%; border: 0; background: #00a884; color: #fff; font-size: 20px; cursor: pointer; flex-shrink: 0; }
    .send:disabled { opacity: .5; }
    .confirm { border: 0; border-radius: 12px; padding: 10px; font-weight: 800; background: #0e3b2e; color: #fff; cursor: pointer; }
  `,
})
export class DiscussionPage implements OnInit, OnDestroy {
  private readonly route = inject(ActivatedRoute);
  private readonly chat = inject(ChatService);

  @ViewChild('thread') thread?: ElementRef<HTMLElement>;

  readonly conv = signal<ConversationView | null>(null);
  readonly error = signal<string | null>(null);
  readonly sending = signal(false);
  readonly sendError = signal<string | null>(null);
  draft = '';

  private id = 0;
  private k: string | null = null;
  private timer: ReturnType<typeof setInterval> | null = null;
  private lastCount = 0;

  readonly waiting = computed(() => {
    const c = this.conv();
    return !!c && c.role === 'BUYER' && c.status === 'OPEN' && !c.messages.some((m) => m.author === 'SELLER');
  });

  readonly quick = computed(() => {
    const c = this.conv();
    if (!c) {
      return [];
    }
    if (c.role === 'SELLER') {
      return ['Disponible ✅', 'Désolé, elle est vendue ❌', 'Dernier prix : … DT', 'Je t’envoie des photos 📸', 'Appelle-moi 📞'];
    }
    return ['Toujours disponible ?', 'C’est quoi le dernier prix ?', 'Tu peux envoyer des photos ?', 'Vous êtes où ?', 'Livraison possible ?'];
  });

  readonly canConfirm = computed(() => {
    const c = this.conv();
    if (!c || (c.role !== 'BUYER' && c.role !== 'SELLER')) {
      return false;
    }
    if (c.soldBy === 'BOTH' || c.soldBy === c.role) {
      return false;
    }
    const other = c.role === 'BUYER' ? 'SELLER' : 'BUYER';
    return c.messages.some((m) => m.author === other) || c.soldBy !== null;
  });

  ngOnInit(): void {
    this.id = Number(this.route.snapshot.paramMap.get('id'));
    this.k = this.route.snapshot.queryParamMap.get('k');
    this.load();
    this.timer = setInterval(() => {
      if (typeof document === 'undefined' || document.visibilityState === 'visible') {
        this.load();
      }
    }, POLL_MS);
  }

  ngOnDestroy(): void {
    if (this.timer) {
      clearInterval(this.timer);
    }
  }

  isMine(m: ChatMessage): boolean {
    const role = this.conv()?.role;
    return role === 'ADMIN' ? m.author === 'TEAM' : m.author === role;
  }

  useQuick(text: string): void {
    this.draft = text;
  }

  onEnter(event: Event): void {
    const e = event as KeyboardEvent;
    if (!e.shiftKey && window.matchMedia('(pointer: fine)').matches) {
      e.preventDefault();
      this.send();
    }
  }

  send(): void {
    const text = this.draft.trim();
    if (!text || this.sending()) {
      return;
    }
    this.sending.set(true);
    this.sendError.set(null);
    this.chat.post(this.id, this.k, text).subscribe({
      next: () => {
        this.sending.set(false);
        this.draft = '';
        this.load();
      },
      error: (e) => {
        this.sending.set(false);
        this.sendError.set(errorMessage(e));
      },
    });
  }

  confirmSold(): void {
    const c = this.conv();
    if (!c) {
      return;
    }
    const question = c.role === 'SELLER' ? 'Confirmer que la pièce est vendue à ce client ?' : 'Confirmer que tu as acheté la pièce ?';
    if (!confirm(question)) {
      return;
    }
    this.chat.sold(this.id, this.k).subscribe({ next: () => this.load(), error: (e) => this.sendError.set(errorMessage(e)) });
  }

  private load(): void {
    this.chat.view(this.id, this.k).subscribe({
      next: (c) => {
        this.conv.set(c);
        if (c.messages.length !== this.lastCount) {
          this.lastCount = c.messages.length;
          setTimeout(() => {
            const el = this.thread?.nativeElement;
            if (el) {
              el.scrollTop = el.scrollHeight;
            }
          }, 30);
        }
      },
      error: (e) => {
        if (!this.conv()) {
          this.error.set(errorMessage(e));
        }
      },
    });
  }
}
