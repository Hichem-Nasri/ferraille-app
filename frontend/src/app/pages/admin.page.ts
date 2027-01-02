import { DatePipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { errorMessage } from '../core/api.service';
import { whatsappLink } from '../core/contact';
import { AdminConversation, ChatService } from '../core/chat';
import { AdminContacts, AdminDispatch, TrackedRequest, TrackedSeller, AdminMessage, DispatchAnswerItem, DispatchQueueItem, FeedbackSummary, AdminPieceOrder } from '../core/models';
import { PushPromptComponent } from '../shared/push-prompt.component';

interface VisitSummary {
  visitsToday: number;
  visitorsToday: number;
  visits7d: number;
  visitors7d: number;
  visits30d: number;
  visitors30d: number;
  visitsTotal: number;
  buyersToday: number;
  buyers7d: number;
  sources: { source: string; visitors: number; visits: number }[];
  daily: { day: string; visits: number; visitors: number }[];
  topPages: { path: string; visits: number }[];
  topReferrers: { source: string; visitors: number }[];
  devices: { device: string; visitors: number }[];
}

interface AdminSeller {
  id: number;
  name: string;
  sellerType: string;
  verified: boolean;
  city?: string;
  demo: boolean;
  activeListings: number;
  soldListings: number;
  soldViaFerraille: number;
  views: number;
  contactClicks: number;
  lastListingAt?: string;
  whatsapp?: string;
}

interface AdminUser {
  id: number;
  fullName: string;
  email?: string;
  phone?: string;
  whatsapp?: string;
  facebookUrl?: string;
  city?: string;
  sellerType: string;
  shopName?: string;
  role: string;
  facebook: boolean;
  activeListings: number;
  verified: boolean;
  createdAt: string;
}

interface SellerInvite {
  sellerId: number;
  name: string;
  whatsapp: string;
  openRequests: number;
  requestTitle: string;
  link: string;
  invitedAt: string | null;
}

interface WaSetup {
  sending: boolean;
  signed: boolean;
  webhookUrl: string;
  verifyToken: string;
  received: number;
}

interface WaConversation {
  waId: string;
  name: string | null;
  sellerName: string | null;
  lastBody: string;
  lastDirection: 'IN' | 'OUT';
  lastAt: string;
  unread: number;
  canReply: boolean;
}

interface WaMessage {
  id: number;
  direction: 'IN' | 'OUT';
  body: string;
  createdAt: string;
  mediaType?: string | null;
}

type AdminTab = 'resume' | 'commandes' | 'demandes' | 'discussions' | 'whatsapp' | 'messages' | 'envois' | 'vendeurs' | 'inscrits' | 'visites';

const TAB_KEY = 'ferraille.adminTab';

interface SentMessages {
  notifications: { id: number; recipient: string; seller: boolean; title: string; body: string; url: string | null; read: boolean; createdAt: string }[];
  emails: { id: number; recipient: string; type: string; url: string | null; sentAt: string }[];
  totals: Record<string, number>;
}

function readTab(): AdminTab {
  try {
    const v = sessionStorage.getItem(TAB_KEY);
    return v === 'commandes' || v === 'demandes' || v === 'discussions' || v === 'whatsapp' || v === 'messages' || v === 'envois' || v === 'vendeurs' || v === 'inscrits' || v === 'visites' ? v : 'resume';
  } catch {
    return 'resume';
  }
}

interface PendingMatch {
  id: number;
  requestId: number;
  buyerName: string;
  buyerPhone: string | null;
  requestCar: string;
  requestText: string;
  listingId: number;
  listingTitle: string;
  listingSlug: string;
  price: number | null;
  city: string | null;
  strong: boolean;
  createdAt: string;
}

@Component({
  selector: 'fr-admin-page',
  standalone: true,
  imports: [PushPromptComponent, DatePipe, RouterLink, FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page wide">
      <div class="head row between">
        <h1 class="h1">Administration</h1>
        <button type="button" class="vbtn" (click)="reload()">Actualiser</button>
      </div>
      <nav class="tabs" role="tablist">
        @for (t of tabs; track t.id) {
          <button type="button" role="tab" class="tab" [class.on]="tab() === t.id" [attr.aria-selected]="tab() === t.id" (click)="setTab(t.id)">{{ t.label }}</button>
        }
      </nav>
      @if (error()) { <div class="error">{{ error() }}</div> }

      @switch (tab()) {
        @case ('resume') {
        <div class="stats">
          <button type="button" class="card stat link" (click)="setTab('demandes')"><span class="value">{{ tracking().length }}</span><span class="muted small">Demandes ouvertes</span></button>
          <button type="button" class="card stat link" (click)="setTab('demandes')"><span class="value">{{ dispatch()?.totals?.available ?? 0 }}</span><span class="muted small">« J'ai la pièce »</span></button>
          <button type="button" class="card stat link" (click)="setTab('messages')"><span class="value">{{ (contacts()?.totals?.today ?? 0) + (contacts()?.totals?.requests_today ?? 0) }}</span><span class="muted small">Contacts aujourd'hui</span></button>
          <button type="button" class="card stat link" (click)="setTab('visites')"><span class="value">{{ visits()?.visitorsToday ?? 0 }}</span><span class="muted small">Visiteurs aujourd'hui</span></button>
        </div>
        @if (contacts(); as c) {
          <div class="card card-pad ads-card">
            <span class="list-title">📣 Pub Meta aujourd'hui</span>
            <div class="ads-row">
              <span><strong>{{ c.totals.ads_visitors_today }}</strong> visiteurs venus de la pub</span>
              <span><strong>{{ c.totals.ads_today }}</strong> contacts depuis la pub</span>
              <span><strong>{{ c.totals.today + c.totals.requests_today }}</strong> contacts au total</span>
            </div>
            <span class="muted small">Compare avec « Contacts sur le site web » dans le Gestionnaire de publicités. Meta compte aussi les gens qui ont seulement vu la pub.</span>
          </div>
        }
        @if (feedback(); as f) {
          <div class="card card-pad ads-card">
            <span class="list-title">🗣️ Retours des acheteurs</span>
            <div class="ads-row">
              <span><strong>{{ f.totals.bought }}</strong> ✅ ont acheté</span>
              <span><strong>{{ f.totals.answered }}</strong> 💬 réponse sans achat</span>
              <span><strong>{{ f.totals.no_answer }}</strong> ❌ sans réponse du vendeur</span>
            </div>
            @for (r of f.latest.slice(0, 6); track $index) {
              <div class="line">
                <span class="ellipsis">{{ r.answer === 'BOUGHT' ? '✅' : r.answer === 'ANSWERED' ? '💬' : '❌' }} {{ r.sellerName }} · {{ r.listingTitle ?? 'demande' }}</span>
                <span class="muted small">{{ r.createdAt | date: 'd MMM HH:mm' }}</span>
              </div>
            } @empty { <span class="muted small">Les acheteurs reçoivent la question 3 h après leur clic, quand ils reviennent sur le site.</span> }
          </div>
        }
        <h2 class="section-title">À faire</h2>
        <div class="card card-pad todo stack">
          @if ((dispatch()?.answers?.length ?? 0) > 0) {
            <button type="button" class="todo-line" (click)="setTab('demandes')">✅ <strong>{{ dispatch()!.answers.length }}</strong> réponse(s) « J'ai la pièce » : préviens l'acheteur<span class="go">›</span></button>
          }
          @if ((dispatch()?.queue?.length ?? 0) > 0) {
            <button type="button" class="todo-line" (click)="setTab('demandes')">📱 <strong>{{ dispatch()!.queue.length }}</strong> demande(s) à envoyer sur WhatsApp à la main<span class="go">›</span></button>
          }
          @if (pendingMatches().length > 0) {
            <button type="button" class="todo-line" (click)="setTab('demandes')">🔔 <strong>{{ pendingMatches().length }}</strong> acheteur(s) à prévenir : une pièce correspond à leur demande<span class="go">›</span></button>
          }
          @if (chatStats().waiting > 0) {
            <button type="button" class="todo-line" (click)="setTab('discussions')">⏳ <strong>{{ chatStats().waiting }}</strong> discussion(s) où le vendeur n'a pas répondu : préviens-le<span class="go">›</span></button>
          }
          @if (unreadMessages() > 0) {
            <button type="button" class="todo-line" (click)="setTab('messages')">💬 <strong>{{ unreadMessages() }}</strong> message(s) non lu(s) chez des vendeurs que tu gères<span class="go">›</span></button>
          }
          @if (todayCount() > 0) {
            <button type="button" class="todo-line" (click)="setTab('inscrits')">👋 <strong>{{ todayCount() }}</strong> inscrit(s) aujourd'hui<span class="go">›</span></button>
          }
          @if (!(dispatch()?.answers?.length) && !(dispatch()?.queue?.length) && unreadMessages() === 0 && todayCount() === 0) {
            <span class="muted small">Rien d'urgent. Tout part automatiquement.</span>
          }
        </div>
        <fr-push-prompt />
        <h2 class="section-title">Pixel Meta</h2>
        <div class="card card-pad stack pixel">
          <span class="muted small">Identifiant du pixel (Gestionnaire d'événements Meta). Le site envoie alors à Meta les vues de pièces, les demandes et les clics WhatsApp.</span>
          <div class="row pixel-row">
            <input class="input grow" inputmode="numeric" placeholder="Ex : 123456789012345" [(ngModel)]="pixelId" aria-label="Identifiant du pixel Meta">
            <button type="button" class="btn btn-primary" (click)="savePixel()" [disabled]="pixelSaving()">Enregistrer</button>
          </div>
          @if (pixelMessage()) { <span class="small">{{ pixelMessage() }}</span> }
        </div>
        <h2 class="section-title">Google Analytics 4</h2>
        <div class="card card-pad stack pixel">
          <span class="muted small">ID de mesure du flux Web (Google Analytics → Administration → Flux de données). Le site envoie alors les pages vues, les vues de pièces, les contacts vendeurs, les demandes et les inscriptions.</span>
          <div class="row pixel-row">
            <input class="input grow" placeholder="Ex : G-AB12CD34EF" [(ngModel)]="ga4Id" aria-label="ID de mesure Google Analytics 4">
            <button type="button" class="btn btn-primary" (click)="saveGa4()" [disabled]="ga4Saving()">Enregistrer</button>
          </div>
          @if (ga4Message()) { <span class="small">{{ ga4Message() }}</span> }
        </div>
        }
        @case ('demandes') {
        @if (pendingMatches().length > 0) {
          <h2 class="section-title">🔔 Acheteurs à prévenir : une pièce correspond à leur demande</h2>
          @for (m of pendingMatches(); track m.id) {
            <article class="card card-pad stack chat-line" [class.wait]="m.strong">
              <div class="row between wrap">
                <span class="strong">{{ m.buyerName }} · {{ m.requestCar }}</span>
                <span class="muted small">{{ m.strong ? 'Même pièce' : 'Même catégorie' }}</span>
              </div>
              <span class="small">Cherche : {{ m.requestText }}</span>
              <span class="small">Trouvé : <a [href]="'/piece/' + m.listingId + '/' + m.listingSlug" target="_blank" rel="noopener">{{ m.listingTitle }}</a> · {{ m.price !== null ? m.price + ' DT' : 'Prix à discuter' }}@if (m.city) { · {{ m.city }} }</span>
              <div class="row wrap gap8">
                @if (m.buyerPhone) {
                  <a class="btn btn-primary" [href]="matchLink(m)" target="_blank" rel="noopener" (click)="matchNotified(m)">📲 Prévenir l'acheteur</a>
                }
                <button type="button" class="btn btn-ghost" (click)="matchNotified(m)">Déjà prévenu</button>
              </div>
            </article>
          }
        }
        <div class="row gap8 wrap rebuild">
          <button type="button" class="btn btn-ghost" (click)="rebuildMatches()" [disabled]="rebuilding()">{{ rebuilding() ? 'Recherche…' : '🔎 Chercher des annonces pour toutes les demandes' }}</button>
          @if (rebuildResult() !== null) { <span class="small muted">{{ rebuildResult() }} nouvelle(s) correspondance(s)</span> }
        </div>
        <div class="card card-pad stack digest">
          <strong>✉️ Récapitulatif par email aux vendeurs</strong>
          <span class="muted small">Un seul email par vendeur avec les demandes des 7 derniers jours qu'il n'a pas encore vues ou auxquelles il n'a pas répondu (8 au maximum). Un vendeur ne le reçoit qu'une fois par 24 h.</span>
          <div class="row gap8 wrap">
            @if (!digestConfirm()) {
              <button type="button" class="btn btn-primary" (click)="digestConfirm.set(true)" [disabled]="digestSending()">Envoyer le récapitulatif par email</button>
            } @else {
              <button type="button" class="btn btn-primary" (click)="sendDigests()" [disabled]="digestSending()">{{ digestSending() ? 'Envoi…' : 'Confirmer l’envoi' }}</button>
              <button type="button" class="btn btn-ghost" (click)="digestConfirm.set(false)" [disabled]="digestSending()">Annuler</button>
            }
          </div>
          @if (digestResult()) { <span class="small">{{ digestResult() }}</span> }
        </div>
        @if (invites().length > 0) {
          <h2 class="section-title">🔔 Inviter les vendeurs aux notifications</h2>
          <div class="card card-pad stack invites">
            <span class="muted small">Un seul message par vendeur : il ouvre son lien, répond, accepte les notifications, et reçoit ensuite toutes les demandes tout seul.</span>
            @for (v of invites(); track v.sellerId) {
              <div class="msg-line row between invite-line" [attr.data-seller-id]="v.sellerId">
                <span class="small"><strong>{{ v.name }}</strong> · {{ v.openRequests }} demande{{ v.openRequests > 1 ? 's' : '' }}
                  @if (v.invitedAt) { <span class="muted"> · invité le {{ v.invitedAt | date: 'd MMM' }}</span> }</span>
                <a class="vbtn wa invite-wa" [href]="inviteWa(v)" target="_blank" rel="noopener" (click)="markInvited(v)">WhatsApp</a>
              </div>
            }
          </div>
        }
        @if (tracking().length > 0) {
          <h2 class="section-title">Demandes en cours</h2>
          <div class="stack track-list">
            @for (t of tracking(); track t.id) {
              <details class="card card-pad track">
                <summary class="stack">
                  <span class="small"><strong>{{ t.title }}</strong></span>
                  <span class="muted small">{{ t.buyerName }} · {{ t.createdAt | date: 'd MMM HH:mm' }}</span>
                  <span class="row gap6 chips">
                    <span class="chip">📤 {{ t.sent }} envoyé{{ t.sent > 1 ? 's' : '' }}</span>
                    <span class="chip">👀 {{ t.seen }} vu{{ t.seen > 1 ? 's' : '' }}</span>
                    <span class="chip ok">✅ {{ t.yes }} l'ont</span>
                    <span class="chip">❌ {{ t.no }}</span>
                    <span class="chip">⏳ {{ t.waiting }}</span>
                  </span>
                </summary>
                @for (v of t.sellers; track $index) {
                  <div class="msg-line row between track-line">
                    <span class="small"><strong>{{ v.name }}</strong>
                      <span class="muted"> · {{ dispatchChannel(v.channel) }}</span>
                      @if (v.whatsAppAt) { <span class="ok"> · 📱 WhatsApp auto ✓</span> }
                      @else if (v.whatsAppError) { <span class="muted"> · 📱 WhatsApp : {{ v.whatsAppError }}</span> }</span>
                    <span class="small">
                      @if (v.answer === 'YES') {
                        <span class="ok">✅ L'a@if (v.price) { · {{ v.price }} DT }</span>
                      } @else if (v.answer === 'NO') {
                        ❌ Ne l'a pas
                      } @else if (v.seenAt) {
                        👀 Vu {{ v.seenAt | date: 'd MMM HH:mm' }}
                      } @else if (v.sentAt) {
                        📤 Envoyé
                      } @else {
                        <span class="muted">À envoyer sur WhatsApp</span>
                      }
                    </span>
                  </div>
                } @empty { <span class="muted small">Aucun vendeur concerné pour l'instant.</span> }
                <div class="stack buyer-msg">
                  <span class="small strong">📬 Écrire à l'acheteur</span>
                  <textarea #bm class="input" rows="3" maxlength="1000" placeholder="Ex. : un vendeur démonte la même voiture, voici son annonce : https://ferraille-tn.com/piece/…"></textarea>
                  <div class="row gap8 wrap">
                    <button type="button" class="btn btn-primary" [disabled]="buyerMsgSending() === t.id" (click)="messageBuyer(t.id, bm.value); bm.value = ''">Envoyer</button>
                    @if (buyerMsgResult()[t.id]; as r) { <span class="small muted">{{ r }}</span> }
                  </div>
                </div>
              </details>
            }
          </div>
        }

        @if (dispatch(); as d) {
          <h2 class="section-title">Envoi aux vendeurs</h2>
          <div class="stats">
            <div class="card stat"><span class="value">{{ d.queue.length }}</span><span class="muted small">À envoyer</span></div>
            <div class="card stat"><span class="value">{{ d.totals.sent }}</span><span class="muted small">Envoyées (30 j)</span></div>
            <div class="card stat"><span class="value">{{ d.totals.answered }}</span><span class="muted small">Réponses</span></div>
            <div class="card stat"><span class="value">{{ d.totals.available }}</span><span class="muted small">« J'ai la pièce »</span></div>
          </div>
          <div class="grid-lists">
            <div class="card card-pad">
              <div class="row between"><span class="list-title">File d'envoi WhatsApp</span>
                <button type="button" class="vbtn" (click)="refreshDispatch()">Recalculer</button></div>
              <p class="muted small">Touche « Envoyer » : WhatsApp s'ouvre avec le message prêt, avec le lien de réponse pour la casse. La ligne disparaît ensuite.</p>
              @for (q of d.queue; track q.dispatchId) {
                <div class="msg-line stack">
                  <span class="small"><strong>{{ q.sellerName }}</strong> ← {{ q.requestTitle }}</span>
                  <div class="row gap6">
                    @if (q.sellerWhatsapp || q.sellerPhone) {
                      <a class="vbtn wa" [href]="dispatchWa(q)" target="_blank" rel="noopener" (click)="markSent(q)">Envoyer</a>
                    }
                    <button type="button" class="vbtn" (click)="skip(q)">Ignorer</button>
                  </div>
                </div>
              } @empty { <span class="muted small">Rien à envoyer. Chaque nouvelle demande arrive ici automatiquement.</span> }
            </div>
            <div class="card card-pad">
              <span class="list-title">Casses qui ont la pièce</span>
              @for (a of d.answers; track $index) {
                <div class="msg-line stack">
                  <span class="small"><strong>{{ a.sellerName }}</strong>@if (a.price) { · {{ a.price }} DT } → {{ a.buyerName }}</span>
                  <span class="muted small">{{ a.requestTitle }} · {{ a.answeredAt | date: 'd MMM HH:mm' }}</span>
                  @if (a.buyerWhatsapp || a.buyerPhone) { <a class="vbtn wa" [href]="answerWa(a)" target="_blank" rel="noopener">Prévenir l'acheteur</a> }
                </div>
              } @empty { <span class="muted small">Aucune réponse pour l'instant.</span> }
            </div>
          </div>
        }

        }
        @case ('whatsapp') {
          @if (waSetup(); as w) {
            @if (!w.sending || w.received === 0) {
              <div class="card card-pad stack wa-setup">
                <span class="strong">Configuration WhatsApp</span>
                <span class="small">{{ w.sending ? '✅' : '⏳' }} Envoi automatique des demandes {{ w.sending ? 'actif' : 'pas encore branché (jeton et identifiant du numéro dans GitHub)' }}</span>
                <span class="small">{{ w.received > 0 ? '✅' : '⏳' }} Réception des messages : dans Meta, WhatsApp → Configuration → Webhook, colle ces deux valeurs puis abonne-toi au champ « messages ».</span>
                <label class="small strong">URL de rappel</label>
                <div class="row gap8"><input class="input grow" [value]="w.webhookUrl" readonly><button type="button" class="vbtn" (click)="copy(w.webhookUrl)">Copier</button></div>
                <label class="small strong">Jeton de vérification</label>
                <div class="row gap8"><input class="input grow" [value]="w.verifyToken" readonly><button type="button" class="vbtn" (click)="copy(w.verifyToken)">Copier</button></div>
                <span class="small">{{ w.signed ? '✅ Signature des messages vérifiée' : '⚠️ Ajoute la clé secrète de l’appli Meta dans le secret GitHub WHATSAPP_APP_SECRET pour vérifier que les messages viennent bien de Meta.' }}</span>
              </div>
            }
          }
          @if (waThread(); as t) {
            <div class="card card-pad stack wa-thread">
              <div class="row between">
                <button type="button" class="vbtn" (click)="closeWaThread()">‹ Retour</button>
                <span class="strong">{{ t.title }}</span>
              </div>
              <div class="stack wa-msgs">
                @for (m of t.messages; track m.id) {
                  <div class="wa-msg" [class.out]="m.direction === 'OUT'">
                    <span>{{ m.body }}</span>
                    @if (m.mediaType) {
                      @if (waMedia()[m.id]; as media) {
                        @if (media.url) {
                          @switch (m.mediaType) {
                            @case ('audio') { <audio controls [src]="media.url" class="wa-media"></audio> }
                            @case ('image') { <img [src]="media.url" alt="Photo reçue" class="wa-media" /> }
                            @case ('sticker') { <img [src]="media.url" alt="Autocollant" class="wa-media" /> }
                            @case ('video') { <video controls [src]="media.url" class="wa-media"></video> }
                          }
                          <a class="small" [href]="media.url" [download]="'whatsapp-' + m.id">Télécharger</a>
                        } @else if (media.error) {
                          <span class="error small">{{ media.error }}</span>
                        } @else {
                          <span class="muted small">Chargement…</span>
                        }
                      } @else {
                        <button type="button" class="vbtn wa-play" (click)="loadWaMedia(m)">{{ m.mediaType === 'audio' ? '▶ Écouter' : 'Afficher' }}</button>
                      }
                    }
                    <span class="muted tiny">{{ m.createdAt | date: 'd MMM HH:mm' }}</span>
                  </div>
                }
              </div>
              @if (t.canReply) {
                <textarea class="input" rows="3" [(ngModel)]="waReply" placeholder="Ta réponse…" maxlength="4000"></textarea>
                @if (waError()) { <div class="error">{{ waError() }}</div> }
                <button type="button" class="btn btn-primary" [disabled]="waSending() || !waReply.trim()" (click)="sendWaReply(t.waId)">{{ waSending() ? 'Envoi…' : 'Envoyer' }}</button>
              } @else {
                <span class="muted small">Plus de 24 h depuis son dernier message : WhatsApp n’autorise plus de réponse libre. Écris-lui depuis ton téléphone ou attends qu'il réécrive.</span>
              }
            </div>
          } @else {
            <h2 class="section-title">Messages WhatsApp reçus</h2>
            <input class="input wa-search" type="search" placeholder="🔎 Chercher par prénom, nom, boutique ou numéro" [ngModel]="waSearch()" (ngModelChange)="waSearch.set($event)">
            @if (waSearch().trim().length >= 2) {
              <div class="card card-pad stack wa-people">
                <span class="strong small">Inscrits trouvés ({{ waPeople().length }})</span>
                @for (u of waPeople(); track u.id) {
                  <div class="row between wa-person">
                    <span class="stack">
                      <strong>{{ u.shopName || u.fullName }}</strong>
                      <span class="muted tiny">{{ u.sellerType === 'PRO' ? 'Casse' : 'Particulier' }}@if (u.city) { · {{ u.city }} } · {{ u.activeListings }} annonce(s)</span>
                    </span>
                    <span class="row gap6">
                      @if (waConvFor(u); as c) {
                        <button type="button" class="vbtn" (click)="openWaThread(c)">Conversation{{ c.canReply ? ' ✓' : '' }}</button>
                      }
                      @if (u.whatsapp || u.phone) {
                        <a class="vbtn wa" [href]="personalWa(u)" target="_blank" rel="noopener">WhatsApp perso</a>
                      }
                    </span>
                  </div>
                } @empty {
                  <span class="muted small">Aucun inscrit ne correspond.</span>
                }
              </div>
            }
            @if (filteredWaConversations().length === 0) {
              <div class="empty card">{{ waSearch().trim() ? 'Aucune conversation ne correspond.' : 'Aucun message reçu pour l\'instant.' }}</div>
            } @else {
              <div class="card wa-list">
                @for (c of filteredWaConversations(); track c.waId) {
                  <button type="button" class="wa-conv" [class.unread]="c.unread > 0" (click)="openWaThread(c)">
                    <span class="row between"><strong>{{ c.sellerName || c.name || ('+' + c.waId) }}</strong><span class="muted tiny">{{ c.lastAt | date: 'd MMM HH:mm' }}</span></span>
                    <span class="small muted">{{ c.lastDirection === 'OUT' ? 'Toi : ' : '' }}{{ c.lastBody }}</span>
                    @if (c.unread > 0) { <span class="wa-badge">{{ c.unread }}</span> }
                  </button>
                }
              </div>
            }
          }
        }
        @case ('discussions') {
          <h2 class="section-title">💬 Discussions acheteurs ↔ vendeurs</h2>
          <div class="stats">
            <div class="card stat"><span class="value">{{ chatStats().total }}</span><span class="muted small">Discussions</span></div>
            <div class="card stat"><span class="value">{{ chatStats().answered }}</span><span class="muted small">Vendeur a répondu</span></div>
            <div class="card stat"><span class="value">{{ chatStats().waiting }}</span><span class="muted small">En attente du vendeur</span></div>
            <div class="card stat"><span class="value">{{ chatStats().sold }}</span><span class="muted small">Ventes</span></div>
          </div>
          @if (adminChats().length === 0) {
            <div class="empty card">Aucune discussion pour le moment.</div>
          }
          @for (c of adminChats(); track c.id) {
            <article class="card card-pad stack chat-line" [class.wait]="c.sellerMessages === 0 && c.status === 'OPEN'">
              <div class="row between wrap">
                <span class="strong">{{ c.buyerName }} → {{ c.sellerName }}</span>
                <span class="muted small">{{ c.lastMessageAt | date: 'd MMM, HH:mm' }}@if (c.test) { · test }</span>
              </div>
              <span class="small">{{ c.listingTitle }}</span>
              <span class="muted small">{{ c.messages }} message(s) · {{ c.lastAuthor === 'SELLER' ? 'Vendeur' : c.lastAuthor === 'BUYER' ? 'Acheteur' : 'Ferraille' }} : {{ c.lastBody }}</span>
              <span class="small">
                @if (c.status === 'SOLD') { 🎉 Vendue ({{ c.soldBy === 'BOTH' ? 'confirmée par les deux' : c.soldBy === 'SELLER' ? 'selon le vendeur' : 'selon l’acheteur' }}) }
                @else if (c.sellerMessages === 0) { ⏳ Le vendeur n'a pas encore répondu{{ c.sellerRead ? ' (il a lu)' : '' }}{{ c.sellerLinkSentAt ? ' · lien envoyé' : '' }} }
                @else { ✅ Le vendeur a répondu }
              </span>
              <div class="row wrap gap8">
                <a class="btn btn-ghost" [routerLink]="['/discussion', c.id]">Ouvrir</a>
                @if (c.sellerPhone) {
                  <a class="btn btn-primary" [href]="sellerChatLink(c)" target="_blank" rel="noopener" (click)="markLinkSent(c)">📲 Prévenir le vendeur</a>
                }
                <a class="btn btn-ghost" [href]="buyerChatLink(c)" target="_blank" rel="noopener">📲 Lien à l'acheteur</a>
              </div>
            </article>
          }
        }
        @case ('messages') {
        @if (contactsError()) {
          <h2 class="section-title">Contacts acheteurs → vendeurs</h2>
          <div class="error">Impossible de charger les contacts : {{ contactsError() }}</div>
        }
        @if (contacts(); as c) {
          <h2 class="section-title">Contacts acheteurs → vendeurs</h2>
          <div class="stats">
            <div class="card stat"><span class="value">{{ c.totals.today }}</span><span class="muted small">Aujourd'hui</span></div>
            <div class="card stat"><span class="value">{{ c.totals.week }}</span><span class="muted small">7 jours</span></div>
            <div class="card stat"><span class="value">{{ c.totals.month }}</span><span class="muted small">30 jours</span>
              <span class="muted small">WhatsApp {{ c.totals.whatsapp }} · Appel {{ c.totals.appel }} · Messenger {{ c.totals.messenger }} · Message {{ c.totals.message }}</span></div>
          </div>
          <div class="grid-lists">
            <div class="card card-pad">
              <span class="list-title">Messages reçus sur le site</span>
              @for (m of c.messages; track m.id) {
                <div class="msg-line stack">
                  <div class="line">
                    <a class="ellipsis" [routerLink]="['/piece', m.listingId, m.listingSlug]">{{ m.listingTitle }}</a>
                    <span class="muted small">{{ m.createdAt | date: 'd MMM HH:mm' }}</span>
                  </div>
                  <span class="small"><strong>{{ m.senderName }}</strong> ({{ m.senderPhone }}) → {{ m.sellerName }}
                    @if (m.managedSeller) { <span class="pill">géré par toi</span> }
                    @if (!m.read) { <span class="pill ok">non lu</span> }
                  </span>
                  @if (m.offer !== null) { <span class="small ok">💰 Offre : {{ m.offer }} DT</span> }
                  <span class="small msg-body">{{ m.body }}</span>
                  <a class="vbtn wa" [href]="replyBuyer(m)" target="_blank" rel="noopener">Répondre à l'acheteur sur WhatsApp</a>
                  @if (m.sellerPhone) {
                    <a class="vbtn wa" [href]="forwardToSeller(m)" target="_blank" rel="noopener">Transmettre au vendeur sur WhatsApp</a>
                  }
                </div>
              } @empty { <span class="muted small">Aucun message pour l'instant.</span> }
            </div>
            <div class="card card-pad">
              <span class="list-title">Derniers clics de contact</span>
              @for (e of c.events; track $index) {
                <div class="line">
                  <span class="ellipsis">@if (e.fromAds) { <span class="ads-tag">PUB</span> }<strong>{{ channelLabel(e.channel) }}</strong> · <a [routerLink]="['/piece', e.listingId, e.listingSlug]">{{ e.listingTitle }}</a> · {{ e.sellerName }}</span>
                  <span class="muted small">{{ e.createdAt | date: 'd MMM HH:mm' }}</span>
                </div>
              } @empty { <span class="muted small">Aucun contact enregistré depuis la mise en place du suivi.</span> }
            </div>
          </div>
        }

        }
        @case ('envois') {
          @if (sent(); as e) {
            <div class="stats">
              <div class="card stat" [class.alert]="e.totals['sans_reponse'] > 0"><span class="value">{{ e.totals['sans_reponse'] }}</span><span class="muted small">Messages d'acheteurs sans réponse (14 j)</span></div>
              <div class="card stat"><span class="value">{{ e.totals['whatsapp'] }}</span><span class="muted small">Messages transférés sur WhatsApp (24 h)</span></div>
              <div class="card stat"><span class="value">{{ e.totals['notifications'] }}</span><span class="muted small">Notifications du site (24 h)</span></div>
              <div class="card stat"><span class="value">{{ e.totals['lus'] }}</span><span class="muted small">Notifications lues</span></div>
              <div class="card stat"><span class="value">{{ e.totals['emails'] }}</span><span class="muted small">Emails (24 h)</span></div>
              <div class="card stat"><span class="value">{{ e.totals['desinscrits'] }}</span><span class="muted small">Désinscrits</span></div>
            </div>
            <h2 class="section-title">🔔 Notifications du site</h2>
            <span class="muted small">Avis automatiques (nouvelle demande, suivi d'achat…), envoyés aussi par e-mail et sur le téléphone. Ce ne sont pas des messages d'acheteurs.</span>
            <div class="stack sent-list">
              @for (n of e.notifications; track n.id) {
                <div class="card card-pad stack sent">
                  <div class="row between wrap">
                    <span class="small"><strong>{{ n.recipient }}</strong> <span class="muted">· {{ n.seller ? 'vendeur' : 'acheteur' }}</span></span>
                    <span class="small muted">{{ n.createdAt | date: 'd MMM HH:mm' }} · @if (n.read) { <span class="ok">✓ lu</span> } @else { non lu }</span>
                  </div>
                  <span class="small strong">{{ n.title }}</span>
                  <span class="small sent-body">{{ n.body }}</span>
                  @if (n.url && n.url !== '/messages') { <a class="small" [href]="n.url" target="_blank" rel="noopener">{{ n.url }}</a> }
                </div>
              } @empty { <span class="muted small">Aucun message pour l'instant.</span> }
            </div>
            <h2 class="section-title">✉️ Emails envoyés</h2>
            <div class="card card-pad stack">
              @for (m of e.emails; track m.id) {
                <div class="msg-line row between">
                  <span class="small"><strong>{{ m.recipient }}</strong> <span class="muted">· {{ m.type }}</span></span>
                  <span class="small muted">{{ m.sentAt | date: 'd MMM HH:mm' }}</span>
                </div>
              } @empty { <span class="muted small">Aucun email pour l'instant.</span> }
            </div>
            <span class="muted small">Les messages WhatsApp que tu envoies toi-même n'apparaissent pas ici.</span>
          } @else {
            <div class="muted">Chargement…</div>
          }
        }
        @case ('vendeurs') {
        <div class="stats">
          <div class="card stat"><span class="value">{{ sellerTotals().contacts }}</span><span class="muted small">Clics contact</span></div>
          <div class="card stat"><span class="value">{{ sellerTotals().views }}</span><span class="muted small">Vues annonces</span></div>
          <div class="card stat"><span class="value">{{ sellerTotals().sold }}</span><span class="muted small">Pièces vendues</span></div>
          <div class="card stat"><span class="value">{{ sellerTotals().via }}</span><span class="muted small">Vendues grâce à Ferraille</span></div>
        </div>
        <div class="card table-wrap">
          <table>
            <thead>
              <tr><th>Vendeur</th><th>Ville</th><th>En ligne</th><th>Vues</th><th>Contacts</th><th>Vendues</th><th>Via Ferraille</th><th>Dernière annonce</th><th></th></tr>
            </thead>
            <tbody>
              @for (s of sellers(); track s.id) {
                <tr [class.demo]="s.demo">
                  <td><a [routerLink]="['/casse', s.id]">{{ s.name }}</a>
                    @if (s.sellerType === 'PRO') { <span class="pill">PRO</span> }
                    @if (s.verified) { <span class="pill ok">✓</span> }
                    @if (s.demo) { <span class="pill">démo</span> }</td>
                  <td>{{ s.city || '—' }}</td>
                  <td>{{ s.activeListings }}</td>
                  <td>{{ s.views }}</td>
                  <td class="strong">{{ s.contactClicks }}</td>
                  <td>{{ s.soldListings }}</td>
                  <td>{{ s.soldViaFerraille }}</td>
                  <td>{{ s.lastListingAt ? (s.lastListingAt | date: 'd MMM HH:mm') : '—' }}</td>
                  <td>@if (!s.demo) { <a routerLink="/vendre/lot" [queryParams]="{ pour: s.id, nom: s.name }">Publier pour lui</a>
                    · <button type="button" class="linkbtn" (click)="publishLink(s)">Lien de publication</button>
                    @if (links()[s.id]; as url) {
                      <div class="small linkbox"><a [href]="url" target="_blank" rel="noopener">{{ url }}</a>
                        @if (s.whatsapp) { · <a [href]="linkWa(s, url)" target="_blank" rel="noopener">Envoyer sur WhatsApp</a> }</div>
                    } }</td>
                </tr>
              } @empty {
                <tr><td colspan="9" class="muted">Aucun vendeur pour le moment.</td></tr>
              }
            </tbody>
          </table>
        </div>
        <p class="muted small">« Contacts » = clics sur WhatsApp, Messenger ou Appeler. « Via Ferraille » = le vendeur a indiqué que la vente s'est faite grâce au site.</p>

        <details class="card card-pad managed">
          <summary class="strong">Ajouter une casse qui m'envoie ses pièces (publication assistée)</summary>
          <form class="stack mform" (ngSubmit)="createManaged()">
            <p class="muted small">Pour une casse qui t'envoie ses photos sur WhatsApp et t'a <strong>donné son accord</strong> pour publier à sa place. Les acheteurs la contacteront directement sur son numéro.</p>
            <div class="mgrid">
              <input class="input" name="mName" [(ngModel)]="mName" placeholder="Nom du responsable" required maxlength="120">
              <input class="input" name="mShop" [(ngModel)]="mShop" placeholder="Nom de la casse" maxlength="120">
              <input class="input" name="mWa" [(ngModel)]="mWa" placeholder="WhatsApp (ex. 98123456)" maxlength="30">
              <input class="input" name="mCity" [(ngModel)]="mCity" placeholder="Ville" maxlength="80">
              <input class="input wide" name="mAddr" [(ngModel)]="mAddr" placeholder="Adresse (facultatif)" maxlength="200">
            </div>
            <label class="row consent"><input type="checkbox" name="mConsent" [(ngModel)]="mConsent"> Le vendeur m'a donné son accord pour publier ses pièces sur Ferraille.</label>
            @if (mMessage()) { <span class="small">{{ mMessage() }}</span> }
            <button type="submit" class="btn btn-primary" [disabled]="!mName.trim() || !mWa.trim() || !mConsent || mBusy()">Créer le vendeur puis publier ses pièces</button>
          </form>
        </details>

        }
        @case ('inscrits') {
        <h2 class="section-title">Inscrits</h2>
        <div class="stats">
          <div class="card stat"><span class="value">{{ realUsers().length }}</span><span class="muted small">Inscrits réels</span></div>
          <div class="card stat"><span class="value">{{ todayCount() }}</span><span class="muted small">Aujourd'hui</span></div>
          <div class="card stat"><span class="value">{{ facebookCount() }}</span><span class="muted small">Via Facebook</span></div>
          <div class="card stat"><span class="value">{{ sellersCount() }}</span><span class="muted small">Avec annonces</span></div>
        </div>
        <div class="card table-wrap">
          <table>
            <thead>
              <tr><th>Inscrit le</th><th>Nom</th><th>E-mail</th><th>WhatsApp / tél.</th><th>Ville</th><th>Type</th><th>Annonces</th><th>Vérifié</th></tr>
            </thead>
            <tbody>
              @for (u of realUsers(); track u.id) {
                <tr>
                  <td>{{ u.createdAt | date: 'd MMM HH:mm' }}</td>
                  <td>{{ u.shopName || u.fullName }} @if (u.facebook) { <span class="tag">FB</span> } @if (u.role === 'ADMIN') { <span class="tag">admin</span> }</td>
                  <td>@if (u.email) { <a [href]="'mailto:' + u.email">{{ u.email }}</a> } @else { <span class="muted">—</span> }</td>
                  <td>{{ u.whatsapp || u.phone || '—' }}</td>
                  <td>{{ u.city || '—' }}</td>
                  <td>{{ u.sellerType === 'PRO' ? 'Casse' : 'Particulier' }}</td>
                  <td>@if (u.activeListings) { <a [routerLink]="['/casse', u.id]">{{ u.activeListings }}</a> } @else { 0 }</td>
                  <td><button type="button" class="vbtn" [class.on]="u.verified" (click)="toggleVerified(u)">{{ u.verified ? '✓ Vérifié' : 'Vérifier' }}</button></td>
                </tr>
              } @empty {
                <tr><td colspan="8" class="muted">Aucun inscrit pour le moment.</td></tr>
              }
            </tbody>
          </table>
        </div>
        <span class="muted small">Tes propres visites ne sont plus comptées sur les appareils où tu t'es connecté en admin. « Acheteurs » = visiteurs uniques de l'accueil, des catégories et des fiches pièces. </span>
        <span class="muted small">Les comptes de démo (&#64;demo.ferraille.tn) et les comptes supprimés sont masqués.</span>
        }
        @case ('commandes') {
          <h2 class="section-title">Commandes ({{ orders().length }})</h2>
          <div class="stats">
            <div class="card stat"><span class="value">{{ orderCount('NEW') }}</span><span class="muted small">En attente</span></div>
            <div class="card stat"><span class="value">{{ orderCount('ACCEPTED') }}</span><span class="muted small">Acceptées</span></div>
            <div class="card stat"><span class="value">{{ orderCount('DONE') }}</span><span class="muted small">Livrées 💰</span></div>
            <div class="card stat"><span class="value">{{ orderCount('REFUSED') + orderCount('CANCELLED') + orderCount('NOT_DONE') }}</span><span class="muted small">Refusées / annulées</span></div>
          </div>
          @if (!orders().length) {
            <div class="card card-pad muted">Aucune commande pour l'instant.</div>
          }
          @for (o of orders(); track o.id) {
            <div class="card card-pad stack gap6">
              <span class="row gap6"><b>{{ orderStatus(o.status) }}</b>@if (o.test) {<span class="muted small">test</span>}<span class="muted small">{{ when(o.createdAt) }}</span></span>
              <a [href]="'/piece/' + o.listingId" target="_blank" rel="noopener">#{{ o.listingId }} {{ o.piece }}</a>
              <span class="muted small">{{ o.buyerName }} ({{ o.city }}) → {{ o.seller }} · {{ o.mode }}{{ o.source ? ' · ' + o.source : '' }}</span>
              <span class="small">
                {{ o.sellerSent ? '📨 vendeur prévenu' : '⚠️ vendeur pas prévenu' }}
                · {{ o.openedAt ? '👀 lien ouvert ' + when(o.openedAt) : 'lien pas ouvert' }}
                @if (o.answeredAt) { · réponse {{ when(o.answeredAt) }} }
                @if (o.answeredAt) { · {{ o.buyerSent ? 'acheteur prévenu' : '⚠️ acheteur pas prévenu' }} }
                @if (o.doneAt) { · clôturée {{ when(o.doneAt) }} }
              </span>
              @if (o.sellerError) { <span class="muted small">Erreur WhatsApp : modèle pas encore validé ou numéro invalide</span> }
              <div class="row gap6 wrap">
                @if (o.sellerPhone && (o.status === 'NEW' || o.status === 'ACCEPTED')) {
                  <a class="btn btn-primary small-btn" [href]="sellerWa(o)" target="_blank" rel="noopener">📲 Prévenir le vendeur</a>
                }
                <a class="btn btn-ghost small-btn" [href]="'/commande/v/' + o.sellerToken" target="_blank" rel="noopener">Page vendeur</a>
                <a class="btn btn-ghost small-btn" [href]="'/commande/' + o.buyerToken" target="_blank" rel="noopener">Page acheteur</a>
              </div>
            </div>
          }
        }
        @case ('visites') {
        @if (visits(); as v) {
          <h2 class="section-title">Visites</h2>
          <div class="stats">
            <div class="card stat"><span class="value">{{ v.visitorsToday }}</span><span class="muted small">Visiteurs aujourd'hui</span><span class="muted small">{{ v.visitsToday }} pages vues</span></div>
            <div class="card stat"><span class="value">{{ v.visitors7d }}</span><span class="muted small">Visiteurs · 7 jours</span><span class="muted small">{{ v.visits7d }} pages vues</span></div>
            <div class="card stat"><span class="value">{{ v.visitors30d }}</span><span class="muted small">Visiteurs · 30 jours</span><span class="muted small">{{ v.visits30d }} pages vues</span></div>
            <div class="card stat"><span class="value">{{ v.buyersToday }}</span><span class="muted small">Acheteurs aujourd'hui</span><span class="muted small">{{ v.buyers7d }} sur 7 jours</span></div>
          </div>
          @if (v.daily.length) {
            <div class="card card-pad chart">
              <span class="muted small">Visiteurs par jour (30 jours)</span>
              <div class="bars">
                @for (d of v.daily; track d.day) {
                  <div class="bar-col" [title]="d.day + ' : ' + d.visitors + ' visiteurs, ' + d.visits + ' pages'">
                    <span class="bar-value">{{ d.visitors }}</span>
                    <div class="bar" [style.height.%]="barHeight(d.visitors)"></div>
                    <span class="bar-label">{{ d.day.slice(8) }}</span>
                  </div>
                }
              </div>
            </div>
          }
          <div class="grid-lists">
            <div class="card card-pad">
              <span class="list-title">Pages les plus vues</span>
              @for (p of v.topPages; track p.path) { <div class="line"><span class="ellipsis">{{ p.path }}</span><strong>{{ p.visits }}</strong></div> }
            </div>
            <div class="card card-pad">
              <span class="list-title">Campagnes (?src=…)</span>
              @for (s of v.sources; track s.source) { <div class="line"><span>{{ s.source }}</span><strong>{{ s.visitors }}</strong></div> }
              @empty { <span class="muted small">Ajoute ?src=fb, ?src=tiktok ou ?src=groupe à tes liens partagés.</span> }
              <span class="list-title spaced">Sites d'origine</span>
              @for (r of v.topReferrers; track r.source) { <div class="line"><span>{{ r.source }}</span><strong>{{ r.visitors }}</strong></div> }
              <span class="list-title spaced">Appareils</span>
              @for (d of v.devices; track d.device) { <div class="line"><span>{{ d.device }}</span><strong>{{ d.visitors }}</strong></div> }
            </div>
          </div>
        }
        }
      }
    </div>
  `,
  styles: `
    .wa-search { margin-bottom: 12px; }
    .wa-people { gap: 8px; margin-bottom: 12px; }
    .wa-person { padding: 6px 0; border-bottom: 1px solid var(--line-soft); gap: 8px; }
    .gap6 { gap: 6px; }
    .small-btn { padding: 6px 10px; font-size: 13px; }
    .wrap { flex-wrap: wrap; }
    .ads-card { display: flex; flex-direction: column; gap: 8px; margin-top: 12px; }
    .ads-row { display: flex; flex-wrap: wrap; gap: 8px 18px; }
    .ads-tag { background: #1877f2; color: #fff; font-size: 11px; font-weight: 800; padding: 2px 6px; border-radius: 6px; margin-right: 6px; }
    .pixel { gap: 10px; }
    .pixel-row { gap: 10px; align-items: center; }
    .wa-setup { gap: 8px; margin-bottom: 14px; }
    .invites { gap: 6px; margin-bottom: 14px; }
    .invite-line { gap: 8px; align-items: center; }
    .wa-list { display: flex; flex-direction: column; overflow: hidden; }
    .wa-conv { position: relative; display: flex; flex-direction: column; gap: 4px; padding: 14px 16px; border: 0; border-bottom: 1px solid var(--line); background: none; text-align: left; font: inherit; color: inherit; cursor: pointer; }
    .wa-conv:last-child { border-bottom: 0; }
    .wa-conv.unread { background: #f1f8f3; }
    .wa-badge { position: absolute; right: 14px; bottom: 12px; min-width: 22px; height: 22px; border-radius: 11px; background: var(--green); color: #fff; font-size: 12px; font-weight: 700; display: flex; align-items: center; justify-content: center; padding: 0 6px; }
    .wa-thread { gap: 10px; }
    .wa-msgs { gap: 8px; max-height: 60vh; overflow-y: auto; }
    .wa-msg { align-self: flex-start; max-width: 85%; background: #f1f1f1; border-radius: 14px; padding: 8px 12px; display: flex; flex-direction: column; gap: 2px; white-space: pre-wrap; }
    .wa-msg.out { align-self: flex-end; background: #dcf8c6; }
    .wa-media { max-width: 100%; border-radius: 10px; margin-top: 4px; }
    audio.wa-media { width: 260px; }
    .wa-play { align-self: flex-start; margin-top: 4px; }
    .tiny { font-size: 11px; }
    .head { align-items: center; }
    .tabs { display: flex; gap: 8px; overflow-x: auto; position: sticky; top: 0; z-index: 5; background: var(--bg, #f6f7f5); padding: 8px 0; scrollbar-width: none; }
    .tabs::-webkit-scrollbar { display: none; }
    .tab { flex-shrink: 0; border: 1.5px solid var(--line); background: var(--white); color: var(--ink); font-weight: 700; font-size: 14px; padding: 9px 16px; border-radius: 999px; cursor: pointer; }
    .tab.on { background: var(--green); border-color: var(--green); color: #fff; }
    .stat.link { cursor: pointer; text-align: left; font: inherit; color: inherit; }
    .todo { gap: 0; padding-top: 6px; padding-bottom: 6px; }
    .todo-line { display: flex; align-items: center; gap: 8px; width: 100%; padding: 12px 0; border: 0; border-bottom: 1px solid var(--line); background: none; font: inherit; font-size: 15px; color: inherit; text-align: left; cursor: pointer; }
    .todo-line:last-child { border-bottom: 0; }
    .todo-line .go { margin-left: auto; font-size: 22px; color: var(--ink-2); }
    .track-list { gap: 10px; }
    .track summary { cursor: pointer; gap: 4px; list-style: none; }
    .track summary::-webkit-details-marker { display: none; }
    .chips { flex-wrap: wrap; margin-top: 4px; }
    .chip { font-size: 12px; padding: 3px 8px; border-radius: 999px; background: #f1f1f1; }
    .chip.ok, .ok { color: var(--green); font-weight: 600; }
    .track-line { gap: 8px; flex-wrap: wrap; }
    .sent { gap: 4px; }
    .sent-body { white-space: pre-line; color: #444; }
    .buyer-msg { gap: 6px; margin-top: 10px; padding-top: 10px; border-top: 1px solid var(--line, #e6e6e0); }
    .managed summary { cursor: pointer; }
    .msg-line { gap: 4px; padding: 8px 0; border-bottom: 1px solid var(--line-soft); }
    .msg-line .line { border: 0; padding: 0; }
    .msg-body { white-space: pre-wrap; color: var(--ink-2); }
    .vbtn.wa { align-self: flex-start; text-decoration: none; }
    .gap6 { gap: 6px; }
    .linkbtn { background: none; border: 0; color: var(--green); cursor: pointer; padding: 0; font: inherit; text-decoration: underline; }
    .linkbox { margin-top: 4px; word-break: break-all; }
    .mform { gap: 10px; margin-top: 12px; }
    .mgrid { display: grid; gap: 8px; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); }
    .mgrid .wide { grid-column: 1 / -1; }
    .consent { gap: 8px; font-size: 14px; align-items: flex-start; }
    tr.demo { opacity: 0.5; }
    .pill { display: inline-block; margin-inline-start: 4px; font-size: 10px; font-weight: 700; padding: 1px 6px; border-radius: 6px; background: var(--line-soft); color: var(--ink-2); }
    .pill.ok { background: var(--green-soft); color: var(--green); }
    .strong { font-weight: 700; }
    .vbtn { border: 1.5px solid var(--line); background: var(--white); border-radius: 8px; padding: 4px 8px; font-size: 12px; font-weight: 600; cursor: pointer; color: var(--ink-2); }
    .vbtn.on { background: var(--green-soft); border-color: var(--green); color: var(--green); }
    .h1 { font-size: 28px; }
    .chart { display: flex; flex-direction: column; gap: 10px; }
    .bars { display: flex; align-items: flex-end; gap: 4px; height: 160px; }
    .bar-col { flex: 1; min-width: 0; height: 100%; display: flex; flex-direction: column; justify-content: flex-end; align-items: center; gap: 4px; }
    .bar { width: 100%; max-width: 28px; min-height: 2px; background: var(--green); border-radius: 6px 6px 0 0; }
    .bar-value { font-size: 10px; color: var(--muted); }
    .bar-label { font-size: 10px; color: var(--muted); }
    .grid-lists { display: grid; grid-template-columns: repeat(auto-fit, minmax(260px, 1fr)); gap: 12px; }
    .list-title { display: block; font-weight: 700; font-size: 14px; margin-bottom: 8px; }
    .spaced { margin-top: 14px; }
    .line { display: flex; justify-content: space-between; gap: 12px; padding: 6px 0; border-bottom: 1px solid var(--line-soft); font-size: 14px; }
    .ellipsis { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .chat-line { gap: 6px; margin-top: 10px; }
    .rebuild { margin: 12px 0; align-items: center; }
    .chat-line.wait { border-left: 4px solid #f1a90a; }
    .stats { display: grid; grid-template-columns: repeat(auto-fit, minmax(140px, 1fr)); gap: 12px; }
    .stat { padding: 14px; display: flex; flex-direction: column; gap: 2px; border-radius: 16px; }
    .stat.alert { background: #fdecea; }
    .value { font-family: var(--display); font-size: 28px; font-weight: 700; }
    .table-wrap { overflow-x: auto; }
    table { width: 100%; border-collapse: collapse; font-size: 14px; }
    th, td { text-align: left; padding: 12px 14px; border-bottom: 1px solid var(--line-soft); white-space: nowrap; }
    th { font-size: 12px; color: var(--muted); font-weight: 600; text-transform: uppercase; letter-spacing: 0.4px; }
    .tag { font-size: 10px; font-weight: 700; padding: 2px 6px; border-radius: 6px; background: var(--green-soft); color: var(--green-dark); margin-left: 4px; }
  `,
})
export class AdminPage implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly chatApi = inject(ChatService);

  readonly tabs: { id: AdminTab; label: string }[] = [
    { id: 'resume', label: 'Résumé' },
    { id: 'commandes', label: 'Commandes' },
    { id: 'demandes', label: 'Demandes' },
    { id: 'discussions', label: 'Discussions' },
    { id: 'whatsapp', label: 'WhatsApp' },
    { id: 'messages', label: 'Messages' },
    { id: 'envois', label: 'Envois' },
    { id: 'vendeurs', label: 'Vendeurs' },
    { id: 'inscrits', label: 'Inscrits' },
    { id: 'visites', label: 'Visites' },
  ];
  readonly tab = signal<AdminTab>(readTab());
  readonly orders = signal<AdminPieceOrder[]>([]);

  orderStatus(status: string): string {
    return this.orderLabel(status);
  }

  orderCount(status: string): number {
    return this.orders().filter((o) => o.status === status && !o.test).length;
  }

  when(iso: string): string {
    return new Date(iso).toLocaleString('fr-FR', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit', timeZone: 'Africa/Tunis' });
  }

  sellerWa(o: AdminPieceOrder): string {
    const text = `عسلامة 👋 معاك فريق Ferraille.\nجاتك طلبية جديدة على «${o.piece}» من حريف في ${o.city} 🛒\nاقبل ولا ارفض من هنا 👇\nhttps://ferraille-tn.com/commande/v/${o.sellerToken}`;
    return `https://wa.me/${waDigits(o.sellerPhone ?? '')}?text=${encodeURIComponent(text)}`;
  }

  private orderLabel(status: string): string {
    return ({ NEW: '⏳ En attente', ACCEPTED: '✅ Acceptée', REFUSED: '❌ Refusée', CANCELLED: 'Annulée', DONE: '💰 Livrée', NOT_DONE: '⚠️ Non reçue' } as Record<string, string>)[status] ?? status;
  }
  readonly unreadMessages = computed(() => (this.contacts()?.messages ?? []).filter((m) => m.managedSeller && !m.read).length);

  readonly feedback = signal<FeedbackSummary | null>(null);
  pixelId = '';
  readonly pixelSaving = signal(false);
  readonly pixelMessage = signal<string | null>(null);

  loadPixel(): void {
    this.http.get<{ metaPixelId?: string | null; ga4Id?: string | null }>('/api/settings').subscribe({
      next: (s) => {
        this.pixelId = s.metaPixelId ?? '';
        this.ga4Id = s.ga4Id ?? '';
      },
      error: () => undefined,
    });
  }

  savePixel(): void {
    const id = this.pixelId.replace(/\s/g, '');
    if (id && !/^[0-9]{10,20}$/.test(id)) {
      this.pixelMessage.set('L’identifiant du pixel contient seulement des chiffres (10 à 20).');
      return;
    }
    this.pixelSaving.set(true);
    this.http.put<void>('/api/admin/settings/meta-pixel', { metaPixelId: id }).subscribe({
      next: () => {
        this.pixelSaving.set(false);
        this.pixelId = id;
        this.pixelMessage.set(id ? '✅ Pixel enregistré : il est actif pour les visiteurs.' : 'Pixel désactivé.');
      },
      error: () => {
        this.pixelSaving.set(false);
        this.pixelMessage.set('Enregistrement impossible, réessaie.');
      },
    });
  }

  ga4Id = '';
  readonly ga4Saving = signal(false);
  readonly ga4Message = signal<string | null>(null);

  saveGa4(): void {
    const id = this.ga4Id.replace(/\s/g, '').toUpperCase();
    if (id && !/^G-[A-Z0-9]{6,14}$/.test(id)) {
      this.ga4Message.set('L’ID de mesure commence par « G- », par exemple G-AB12CD34EF.');
      return;
    }
    this.ga4Saving.set(true);
    this.http.put<void>('/api/admin/settings/ga4', { ga4Id: id }).subscribe({
      next: () => {
        this.ga4Saving.set(false);
        this.ga4Id = id;
        this.ga4Message.set(id ? '✅ Google Analytics enregistré : actif pour les visiteurs.' : 'Google Analytics désactivé.');
      },
      error: () => {
        this.ga4Saving.set(false);
        this.ga4Message.set('Enregistrement impossible, réessaie.');
      },
    });
  }

  readonly waSetup = signal<WaSetup | null>(null);
  readonly waConversations = signal<WaConversation[]>([]);
  readonly waSearch = signal('');
  readonly filteredWaConversations = computed(() => {
    const q = foldText(this.waSearch());
    if (!q) {
      return this.waConversations();
    }
    return this.waConversations().filter((c) => foldText(`${c.sellerName ?? ''} ${c.name ?? ''} ${c.waId}`).includes(q));
  });
  readonly waPeople = computed(() => {
    const q = foldText(this.waSearch());
    if (q.length < 2) {
      return [];
    }
    const digits = q.replace(/\D/g, '');
    return this.users()
      .filter((u) => foldText(`${u.fullName} ${u.shopName ?? ''}`).includes(q)
        || (digits.length >= 4 && `${u.whatsapp ?? ''} ${u.phone ?? ''}`.replace(/\D/g, '').includes(digits)))
      .slice(0, 8);
  });

  waConvFor(u: AdminUser): WaConversation | undefined {
    const n = waDigits(u.whatsapp || u.phone || '');
    return n ? this.waConversations().find((c) => c.waId === n) : undefined;
  }

  personalWa(u: AdminUser): string {
    return whatsappLink(u.whatsapp || u.phone || '', `عسلامة ${(u.shopName || u.fullName).split(' ')[0]} 👋 معاك فريق Ferraille.`);
  }
  readonly waThread = signal<{ waId: string; title: string; canReply: boolean; messages: WaMessage[] } | null>(null);
  readonly waSending = signal(false);
  readonly waError = signal<string | null>(null);
  readonly waMedia = signal<Record<number, { url?: string; error?: string }>>({});
  waReply = '';

  loadWhatsApp(): void {
    this.http.get<WaSetup>('/api/admin/whatsapp/setup').subscribe({ next: (w) => this.waSetup.set(w), error: () => undefined });
    this.http.get<WaConversation[]>('/api/admin/whatsapp/conversations').subscribe({ next: (c) => this.waConversations.set(c), error: () => undefined });
  }

  openWaThread(c: WaConversation): void {
    this.releaseWaMedia();
    this.waError.set(null);
    this.waReply = '';
    this.http.get<WaMessage[]>(`/api/admin/whatsapp/conversations/${c.waId}`).subscribe({
      next: (messages) => {
        this.waThread.set({ waId: c.waId, title: c.sellerName || c.name || '+' + c.waId, canReply: c.canReply, messages });
        this.waConversations.update((list) => list.map((x) => (x.waId === c.waId ? { ...x, unread: 0 } : x)));
      },
      error: () => undefined,
    });
  }

  closeWaThread(): void {
    this.waThread.set(null);
    this.releaseWaMedia();
    this.loadWhatsApp();
  }

  loadWaMedia(m: WaMessage): void {
    this.waMedia.update((all) => ({ ...all, [m.id]: {} }));
    this.http.get(`/api/admin/whatsapp/messages/${m.id}/media`, { responseType: 'blob' }).subscribe({
      next: (blob) => this.waMedia.update((all) => ({ ...all, [m.id]: { url: URL.createObjectURL(blob) } })),
      error: (e) =>
        this.waMedia.update((all) => ({
          ...all,
          [m.id]: { error: e?.status === 404 ? 'Média plus disponible (Meta le garde 30 jours)' : 'Chargement impossible' },
        })),
    });
  }

  private releaseWaMedia(): void {
    Object.values(this.waMedia()).forEach((media) => media.url && URL.revokeObjectURL(media.url));
    this.waMedia.set({});
  }

  sendWaReply(waId: string): void {
    const text = this.waReply.trim();
    if (!text) {
      return;
    }
    this.waSending.set(true);
    this.waError.set(null);
    this.http.post<void>(`/api/admin/whatsapp/conversations/${waId}/reply`, { text }).subscribe({
      next: () => {
        this.waSending.set(false);
        this.waReply = '';
        this.waThread.update((t) => (t ? { ...t, messages: [...t.messages, { id: Date.now(), direction: 'OUT', body: text, createdAt: new Date().toISOString() }] } : t));
      },
      error: (e) => {
        this.waSending.set(false);
        this.waError.set(e?.error?.message ?? 'Envoi impossible');
      },
    });
  }

  copy(text: string): void {
    void navigator.clipboard?.writeText(text);
  }

  readonly pendingMatches = signal<PendingMatch[]>([]);
  readonly rebuilding = signal(false);
  readonly rebuildResult = signal<number | null>(null);
  readonly sent = signal<SentMessages | null>(null);
  readonly buyerMsgSending = signal<number | null>(null);
  readonly buyerMsgResult = signal<Record<number, string>>({});
  readonly digestConfirm = signal(false);
  readonly digestSending = signal(false);
  readonly digestResult = signal<string | null>(null);

  loadMatches(): void {
    this.http.get<PendingMatch[]>('/api/admin/matches').subscribe({ next: (l) => this.pendingMatches.set(l), error: () => undefined });
  }

  matchLink(m: PendingMatch): string {
    const url = `${location.origin}/piece/${m.listingId}/${m.listingSlug}`;
    const price = m.price !== null ? ` – ${m.price} DT` : '';
    return whatsappLink(m.buyerPhone ?? '', `عسلامة ${m.buyerName} 👋 لقينا قطعة تنجم تهمك لـ ${m.requestCar} على Ferraille:\n${m.listingTitle}${price}${m.city ? ' – ' + m.city : ''}\nشوفها وكلّم البيّاع مباشرة 👇\n${url}`);
  }

  matchNotified(m: PendingMatch): void {
    this.http.post<void>(`/api/admin/matches/${m.id}/notified`, {}).subscribe({ next: () => this.loadMatches(), error: () => undefined });
  }

  messageBuyer(requestId: number, text: string): void {
    const body = text.trim();
    if (!body) {
      return;
    }
    this.buyerMsgSending.set(requestId);
    this.http.post<{ compte: boolean; email: boolean; notifications: boolean }>(`/api/admin/requests/${requestId}/message`, { body }).subscribe({
      next: (r) => {
        this.buyerMsgSending.set(null);
        const ways = [r.compte ? 'boîte du site' : null, r.email ? 'email' : null, r.notifications ? 'notification' : null].filter(Boolean);
        this.buyerMsgResult.update((m) => ({ ...m, [requestId]: ways.length
          ? `✅ Envoyé (${ways.join(', ')})`
          : '⚠️ Enregistré, mais cet acheteur n’a ni compte, ni email, ni notifications : écris-lui sur WhatsApp.' }));
      },
      error: () => {
        this.buyerMsgSending.set(null);
        this.buyerMsgResult.update((m) => ({ ...m, [requestId]: 'Envoi impossible.' }));
      },
    });
  }

  sendDigests(): void {
    this.digestSending.set(true);
    this.http.post<{ sellers: number; requests: number }>('/api/admin/emails/rattrapage?jours=7', {}).subscribe({
      next: (r) => {
        this.digestSending.set(false);
        this.digestConfirm.set(false);
        this.digestResult.set(r.sellers === 0
          ? 'Aucun vendeur à prévenir (déjà prévenus dans les dernières 24 h ou rien en attente).'
          : `✅ ${r.sellers} email${r.sellers > 1 ? 's' : ''} en cours d’envoi, pour ${r.requests} demande${r.requests > 1 ? 's' : ''}.`);
      },
      error: (e) => {
        this.digestSending.set(false);
        this.digestConfirm.set(false);
        this.digestResult.set(e?.error?.message ?? 'Envoi impossible.');
      },
    });
  }

  rebuildMatches(): void {
    this.rebuilding.set(true);
    this.http.post<{ created: number }>('/api/admin/matches/rebuild', {}).subscribe({
      next: (r) => {
        this.rebuilding.set(false);
        this.rebuildResult.set(r.created);
        this.loadMatches();
      },
      error: () => this.rebuilding.set(false),
    });
  }

  readonly adminChats = signal<AdminConversation[]>([]);
  readonly chatStats = computed(() => {
    const list = this.adminChats().filter((c) => !c.test);
    return {
      total: list.length,
      answered: list.filter((c) => c.sellerMessages > 0).length,
      waiting: list.filter((c) => c.sellerMessages === 0 && c.status === 'OPEN').length,
      sold: list.filter((c) => c.status === 'SOLD').length,
    };
  });

  loadChats(): void {
    this.chatApi.admin().subscribe({ next: (list) => this.adminChats.set(list), error: () => undefined });
  }

  sellerChatLink(c: AdminConversation): string {
    const url = `${location.origin}/discussion/${c.id}?k=${c.sellerToken}`;
    return whatsappLink(c.sellerPhone ?? '', `عسلامة 👋 عندك حريف يسأل على « ${c.listingTitle} » في Ferraille.\nجاوبو من هنا 👇\n${url}`);
  }

  buyerChatLink(c: AdminConversation): string {
    const url = `${location.origin}/discussion/${c.id}?k=${c.buyerToken}`;
    return whatsappLink(c.buyerPhone, `عسلامة ${c.buyerName} 👋 البيّاع متاع « ${c.listingTitle} » جاوبك في Ferraille. شوف الإجابة هنا 👇\n${url}`);
  }

  markLinkSent(c: AdminConversation): void {
    this.chatApi.linkSent(c.id).subscribe({ next: () => this.loadChats(), error: () => undefined });
  }

  loadSent(): void {
    this.http.get<SentMessages>('/api/admin/envois').subscribe({ next: (e) => this.sent.set(e), error: () => undefined });
  }

  setTab(tab: AdminTab): void {
    if (tab === 'envois') {
      this.loadSent();
    }
    if (tab === 'whatsapp') {
      this.loadWhatsApp();
    }
    if (tab === 'discussions') {
      this.loadChats();
    }
    this.tab.set(tab);
    try {
      sessionStorage.setItem(TAB_KEY, tab);
    } catch {
      return;
    }
  }

  mName = '';
  mShop = '';
  mWa = '';
  mCity = '';
  mAddr = '';
  mConsent = false;
  readonly mBusy = signal(false);
  readonly mMessage = signal<string | null>(null);

  createManaged(): void {
    this.mBusy.set(true);
    this.mMessage.set(null);
    this.http
      .post<{ id: number; name: string }>('/api/admin/sellers', {
        fullName: this.mName.trim(),
        shopName: this.mShop.trim() || undefined,
        sellerType: this.mShop.trim() ? 'PRO' : 'PARTICULIER',
        whatsapp: this.mWa.trim(),
        city: this.mCity.trim() || undefined,
        address: this.mAddr.trim() || undefined,
        consent: this.mConsent,
      })
      .subscribe({
        next: (r) => {
          this.mBusy.set(false);
          this.router.navigate(['/vendre/lot'], { queryParams: { pour: r.id, nom: r.name } });
        },
        error: (e) => {
          this.mBusy.set(false);
          this.mMessage.set(errorMessage(e));
        },
      });
  }

  toggleVerified(u: AdminUser): void {
    this.http.post<{ verified: boolean }>(`/api/admin/users/${u.id}/verified`, {}).subscribe({
      next: (r) => this.users.update((list) => list.map((x) => (x.id === u.id ? { ...x, verified: r.verified } : x))),
      error: () => undefined,
    });
  }

  readonly users = signal<AdminUser[]>([]);
  readonly sellers = signal<AdminSeller[]>([]);
  readonly sellerTotals = computed(() =>
    this.sellers()
      .filter((s) => !s.demo)
      .reduce(
        (t, s) => ({ contacts: t.contacts + s.contactClicks, views: t.views + s.views, sold: t.sold + s.soldListings, via: t.via + s.soldViaFerraille }),
        { contacts: 0, views: 0, sold: 0, via: 0 },
      ),
  );
  readonly visits = signal<VisitSummary | null>(null);
  readonly error = signal<string | null>(null);

  readonly realUsers = computed(() =>
    this.users().filter((u) => !(u.email ?? '').endsWith('@demo.ferraille.tn') && u.fullName !== 'Compte supprimé'),
  );
  readonly todayCount = computed(() => {
    const today = new Date().toDateString();
    return this.realUsers().filter((u) => new Date(u.createdAt).toDateString() === today).length;
  });
  readonly facebookCount = computed(() => this.realUsers().filter((u) => u.facebook).length);
  readonly sellersCount = computed(() => this.realUsers().filter((u) => u.activeListings > 0).length);

  barHeight(value: number): number {
    const max = Math.max(1, ...(this.visits()?.daily ?? []).map((d) => d.visitors));
    return (value / max) * 85;
  }

  readonly contacts = signal<AdminContacts | null>(null);
  readonly contactsError = signal<string | null>(null);

  forwardToSeller(m: AdminMessage): string {
    return whatsappLink(m.sellerPhone ?? '',
      `عسلامة 👋 هشام من Ferraille. فما حريف يلوّج على « ${m.listingTitle} » : ${m.senderName} – ${m.senderPhone}. كلّمو الله يخليك 🙏`);
  }

  replyBuyer(m: AdminMessage): string {
    return whatsappLink(m.senderPhone, `Bonjour ${m.senderName}, c'est Ferraille. Suite à votre message pour « ${m.listingTitle} » : `);
  }

  channelLabel(c: string): string {
    return ({ whatsapp: 'WhatsApp', appel: 'Appel', messenger: 'Messenger', message: 'Message' } as Record<string, string>)[c] ?? c;
  }

  readonly dispatch = signal<AdminDispatch | null>(null);
  readonly tracking = signal<TrackedRequest[]>([]);
  readonly invites = signal<SellerInvite[]>([]);
  readonly links = signal<Record<number, string>>({});

  loadDispatch(): void {
    this.http.get<AdminDispatch>('/api/admin/dispatch').subscribe({ next: (d) => this.dispatch.set(d), error: () => undefined });
    this.http.get<TrackedRequest[]>('/api/admin/dispatch/tracking').subscribe({ next: (t) => this.tracking.set(t), error: () => undefined });
    this.http.get<SellerInvite[]>('/api/admin/dispatch/invites').subscribe({ next: (i) => this.invites.set(i), error: () => undefined });
  }

  refreshDispatch(): void {
    this.http.post('/api/admin/dispatch/refresh', {}).subscribe({ next: () => this.loadDispatch(), error: () => undefined });
  }

  dispatchChannel(channel: TrackedSeller['channel']): string {
    return channel === 'notification' ? '🔔 Notification' : channel === 'messagerie' ? '💬 Messagerie' : '📱 WhatsApp';
  }

  inviteWa(v: SellerInvite): string {
    const first = (v.name || '').trim().split(' ')[0];
    const count = v.openRequests > 1 ? `${v.openRequests} طلبات` : 'طلب';
    const text = `عسلامة ${first} 👋 هذا هشام من Ferraille.\nعندك ${count} من حرفاء يلوجو على قطع تنجم تكون عندك، آخرهم:\n🔧 ${v.requestTitle}\nجاوب في ثانية من هنا 👇\n${v.link}\nوباش توصلك الطلبات الجاية وحدها، كي يسألك التليفون اضغط «Autoriser» للإشعارات 🔔`;
    return whatsappLink(v.whatsapp, text);
  }

  markInvited(v: SellerInvite): void {
    this.http.post(`/api/admin/dispatch/invites/${v.sellerId}/sent`, {}).subscribe({ error: () => undefined });
    this.invites.update((list) => list.map((x) => (x.sellerId === v.sellerId ? { ...x, invitedAt: new Date().toISOString() } : x)));
  }

  dispatchWa(q: DispatchQueueItem): string {
    const text = `عسلامة ${q.sellerName} 👋 Ferraille هنا. عندنا حريف يلوّج على:\n${q.requestTitle}\nكان عندك القطعة، اضغط هنا وجاوب (دقيقة برك):\n${q.link}`;
    return whatsappLink(q.sellerWhatsapp || q.sellerPhone || '', text);
  }

  markSent(q: DispatchQueueItem): void {
    this.http.post(`/api/admin/dispatch/${q.dispatchId}/sent`, {}).subscribe({ error: () => undefined });
    this.dispatch.update((d) => (d ? { ...d, queue: d.queue.filter((x) => x.dispatchId !== q.dispatchId), totals: { ...d.totals, sent: d.totals.sent + 1 } } : d));
  }

  skip(q: DispatchQueueItem): void {
    this.http.delete(`/api/admin/dispatch/${q.dispatchId}`).subscribe({ error: () => undefined });
    this.dispatch.update((d) => (d ? { ...d, queue: d.queue.filter((x) => x.dispatchId !== q.dispatchId) } : d));
  }

  answerWa(a: DispatchAnswerItem): string {
    return whatsappLink(a.buyerWhatsapp || a.buyerPhone || '', `Bonjour ${a.buyerName}, c'est Ferraille. Bonne nouvelle : ${a.sellerName} a la pièce que vous cherchez (${a.requestTitle})${a.price ? ', à ' + a.price + ' DT' : ''}. Son WhatsApp : ${a.sellerWhatsapp ?? ''}`);
  }

  publishLink(s: AdminSeller): void {
    this.http.post<{ url: string }>(`/api/admin/users/${s.id}/publish-link`, {}).subscribe({
      next: (r) => {
        this.links.update((l) => ({ ...l, [s.id]: r.url }));
        navigator.clipboard?.writeText(r.url).catch(() => undefined);
      },
      error: () => undefined,
    });
  }

  linkWa(s: AdminSeller, url: string): string {
    return whatsappLink(s.whatsapp ?? '', `عسلامة 👋 هذا الرابط متاعك باش تحط قطعك على Ferraille وحدك، من غير كونت ومن غير كلمة سر. تصوّر القطعة، تختار الكرهبة والسوم، وتنشر في دقيقة:\n${url}`);
  }

  reload(): void {
    this.error.set(null);
    this.contactsError.set(null);
    this.ngOnInit();
  }

  ngOnInit(): void {
    this.loadPixel();
    this.loadChats();
    this.loadMatches();
    if (this.tab() === 'whatsapp') {
      this.loadWhatsApp();
    }
    if (this.tab() === 'envois') {
      this.loadSent();
    }
    this.loadDispatch();
    this.http.get<AdminPieceOrder[]>('/api/admin/commandes').subscribe({ next: (o) => this.orders.set(o), error: () => undefined });
    this.http.get<AdminContacts>('/api/admin/contacts').subscribe({
      next: (c) => this.contacts.set(c),
      error: (e) => this.contactsError.set(errorMessage(e)),
    });
    this.http.get<FeedbackSummary>('/api/admin/feedback').subscribe({ next: (f) => this.feedback.set(f), error: () => undefined });
    this.http.get<VisitSummary>('/api/admin/visits').subscribe({ next: (v) => this.visits.set(v), error: () => undefined });
    this.http.get<AdminSeller[]>('/api/admin/sellers').subscribe({ next: (s) => this.sellers.set(s), error: () => undefined });
    this.http.get<AdminUser[]>('/api/admin/users').subscribe({
      next: (u) => this.users.set(u),
      error: (e) =>
        this.error.set(
          e?.status === 403 ? "Accès réservé à l'administrateur. Déconnecte-toi puis reconnecte-toi." : errorMessage(e),
        ),
    });
  }
}

function foldText(value: string): string {
  return value.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().trim();
}

function waDigits(number: string): string {
  let d = number.replace(/\D/g, '');
  if (d.startsWith('00')) {
    d = d.slice(2);
  }
  return d.length === 8 ? `216${d}` : d;
}
