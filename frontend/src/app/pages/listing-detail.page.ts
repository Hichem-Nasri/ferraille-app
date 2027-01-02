import { ChangeDetectionStrategy, Component, Input, OnChanges, OnInit, SimpleChanges, computed, inject, signal, ElementRef, ViewChild } from '@angular/core';
import { Location } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { FavoritesService } from '../core/favorites.service';
import { ApiService, errorMessage } from '../core/api.service';
import { MetaPixelService } from '../core/meta-pixel.service';
import { ChatService, SavedChat } from '../core/chat';
import { FollowUpService } from '../core/follow-up.service';
import { AuthService } from '../core/auth.service';
import { DinarPipe } from '../core/dinar.pipe';
import { GarageService } from '../core/garage.service';
import { MAKES, categoryMeta, conditionLabel } from '../core/labels';
import { SITE_NAME, SeoService } from '../core/seo.service';
import { displayPhone, inAppBrowser, phoneLink, whatsappAppLink, whatsappLink } from '../core/contact';
import { ListingDetail, ListingSummary, SellerProfile, WantedForListing } from '../core/models';
import { slugify } from '../core/slug';
import { looksWanted } from '../core/wanted';
import { IconComponent } from '../shared/icon.component';
import { ListingCardComponent } from '../shared/listing-card.component';
import { ShareImageSheetComponent } from '../shared/share-image-sheet.component';
import { buildShareCaption } from '../shared/share-caption';
import { buildListingImage } from '../core/share-image';
import { PartIconComponent } from '../shared/part-icon.component';
import { PhotoDirective } from '../shared/photo.directive';
import { QuickRequestComponent } from '../shared/quick-request.component';
import { PlateYearInputComponent } from '../shared/plate-year-input.component';
import { OrderFormComponent } from '../shared/order-form.component';

function guestToken(): string | null {
  try {
    return localStorage.getItem('ferraille.publishToken');
  } catch {
    return null;
  }
}

function guestListings(): number[] {
  try {
    const raw = JSON.parse(localStorage.getItem('ferraille.myListings') || '[]');
    return Array.isArray(raw) ? raw.filter((x) => typeof x === 'number') : [];
  } catch {
    return [];
  }
}

function missingCar(title: string, make?: string, model?: string): string {
  const m = (model || '').replace(/\s+/g, ' ').trim();
  if (!m || m.toLowerCase() === 'tous modèles') {
    return '';
  }
  const hay = ' ' + title.toLowerCase().replace(/[^\p{L}\p{N}]+/gu, ' ') + ' ';
  const first = m.toLowerCase().split(/[^\p{L}\p{N}]+/u).find((w) => w.length > 0) ?? '';
  if (first && hay.includes(' ' + first + ' ')) {
    return '';
  }
  const mk = (make || '').trim();
  return ' ' + (!mk || hay.includes(' ' + mk.toLowerCase() + ' ') ? m : `${mk} ${m}`);
}

@Component({
  selector: 'fr-listing-detail-page',
  standalone: true,
  imports: [PhotoDirective, FormsModule, RouterLink, DinarPipe, IconComponent, PartIconComponent, QuickRequestComponent, ShareImageSheetComponent, ListingCardComponent, PlateYearInputComponent, OrderFormComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error()) {
      <div class="page"><div class="error">{{ error() }}</div><a routerLink="/">Retour à l'accueil</a></div>
    }
    @if (listing(); as l) {
      <div class="detail">
      <div class="hero" [style.background]="meta().tint" [style.color]="meta().tone">
        @if (l.photos.length) {
          <div class="slides" #slides (scroll)="onSlide()">
            @for (p of l.photos; track $index) {
              <div class="slide">
                <img [frPhoto]="p" variant="m" [alt]="l.title + ' — photo ' + ($index + 1)"
                     [attr.fetchpriority]="$index === 0 ? 'high' : null" [attr.loading]="$index === 0 ? null : 'lazy'">
              </div>
            }
          </div>
          @if (l.photos.length > 1) {
            <span class="counter">📷 {{ photoIndex() + 1 }} / {{ l.photos.length }}</span>
            <button type="button" class="nav prev" aria-label="Photo précédente" [disabled]="photoIndex() === 0" (click)="goTo(photoIndex() - 1)"><fr-icon name="chevron-left" /></button>
            <button type="button" class="nav next" aria-label="Photo suivante" [disabled]="photoIndex() === l.photos.length - 1" (click)="goTo(photoIndex() + 1)"><fr-icon name="chevron-left" /></button>
          }
        } @else {
          <fr-part-icon [name]="meta().icon" [size]="180" [stroke]="1.6" />
        }
        <div class="hero-actions row between">
          <button type="button" class="icon-btn" aria-label="Retour" (click)="back()"><fr-icon name="chevron-left" /></button>
          <button type="button" class="icon-btn" aria-label="Partager" (click)="share(l)"><fr-icon name="share" [size]="19" /></button>
        </div>
        @if (l.photos.length > 1) {
          <div class="dots">
            @for (p of l.photos; track $index) {
              <button type="button" [class.on]="$index === photoIndex()" (click)="goTo($index)"
                      [attr.aria-label]="'Photo ' + ($index + 1)"></button>
            }
          </div>
        }
      </div>

      <div class="sheet page">
        @if (l.photos.length > 1) {
          <div class="thumbs">
            @for (p of l.photos; track $index) {
              <button type="button" class="thumb" [class.on]="$index === photoIndex()" (click)="goTo($index)" [attr.aria-label]="'Voir la photo ' + ($index + 1)">
                <img [frPhoto]="p" variant="t" alt="" loading="lazy">
              </button>
            }
          </div>
        }
        @if ((isOwner() || isAdmin()) && l.status === 'ACTIVE' && looksWanted(l)) {
          <section class="card card-pad stack gap8 wanted">
            <span class="strong">🔎 Tu cherches cette pièce ?</span>
            <span class="small">Ton annonce ressemble à une <b>recherche</b>. Transforme-la en <b>demande</b> : elle sera envoyée aux vendeurs qui ont des pièces pour ta voiture, et ils te contacteront directement.</span>
            @if (convertError()) { <span class="small error">{{ convertError() }}</span> }
            <button type="button" class="btn btn-primary" [disabled]="converting()" (click)="convertToRequest(l)">{{ converting() ? 'Transformation…' : 'Transformer en demande' }}</button>
          </section>
        }
        @if (converted()) {
          <section class="card card-pad stack gap8 published">
            <span class="strong">✅ Demande créée, l'annonce est retirée du catalogue</span>
            <span class="small">Les vendeurs concernés sont prévenus.</span>
          </section>
        }
        @if (justPublished() && isOwner() && l.status === 'ACTIVE' && !looksWanted(l)) {
          <section class="card card-pad stack gap8 published">
            <span class="strong">🎉 Ta pièce est en ligne !</span>
            <span class="small">Mets-la sur ton <b>statut WhatsApp</b> et dans les <b>groupes Facebook</b> : les clients te contactent directement.</span>
            <button type="button" class="btn btn-primary" (click)="sharing.set(true)"><fr-icon name="share" [size]="18" />Partager ma pièce</button>
          </section>
        }
        @if ((isOwner() || isAdmin()) && l.status === 'ACTIVE' && wanted().length) {
          <section class="card card-pad stack gap8 buyers">
            <span class="strong">🙋 {{ wantedSame() ? wantedSame() + (wantedSame() > 1 ? ' personnes cherchent' : ' personne cherche') + ' cette pièce' : wanted().length + ' demande' + (wanted().length > 1 ? 's' : '') + ' pour cette voiture' }}</span>
            <span class="small rtl">⁧ناس تلوّج على قطعة لكرهبتك. كلّمهم مباشرة و ابعثلهم رابط القطعة⁩</span>
            @for (w of wanted(); track w.id) {
              <div class="stack buyer" [class.same]="w.samePart">
                <span class="small">
                  @if (w.samePart) { <span class="tag">Même pièce</span> } @else { <span class="tag soft">Même voiture</span> }
                  <b>{{ w.make }} {{ w.model }}@if (w.year) { {{ ' ' + w.year }} }</b>
                </span>
                <span class="small">« {{ w.description }} »</span>
                <span class="muted small">{{ w.buyerName }}@if (w.city) { · {{ w.city }} } · {{ publishedLabel(w.createdAt) }}</span>
                <div class="row actions">
                  @if (w.whatsapp || w.phone) {
                    <a class="btn contact whatsapp grow" [href]="wantedWa(w, l)" target="_blank" rel="noopener">{{ w.samePart ? 'J’ai la pièce' : 'Proposer' }} · WhatsApp</a>
                  }
                  @if (w.phone) {
                    <a class="btn btn-ghost icon-only" [href]="call(w.phone)" aria-label="Appeler"><fr-icon name="phone" [size]="20" /></a>
                  }
                </div>
              </div>
            }
          </section>
        }
        @if (sharing()) {
          <fr-share-image-sheet [listing]="l" source="image-publication" (closed)="sharing.set(false)" />
        }

        <div class="stack gap8">
          <div class="row tags">
            <span class="chip chip-dark small-chip">{{ condition() }}</span>
            <a class="chip small-chip" [routerLink]="['/pieces', meta().slug]">{{ meta().label }}</a>
          </div>
          <div class="row title-row">
            <h1 class="title grow">{{ l.title }}</h1>
            @if (!isOwner()) {
              <button type="button" class="fav-btn" [class.on]="isFavorite()" (click)="toggleFavorite(l)"
                      [attr.aria-label]="isFavorite() ? 'Retirer des favoris' : 'Ajouter aux favoris'" [attr.aria-pressed]="isFavorite()">
                <fr-icon name="heart" [size]="24" />
              </button>
            }
          </div>
          @if (favoriteNote()) {
            <span class="small fav-note">{{ favoriteNote() }} <a routerLink="/favoris">Voir mes favoris</a></span>
          }
          @if (l.delivery !== null && l.delivery !== undefined || l.warranty !== null && l.warranty !== undefined) {
            <div class="row services">
              @if (l.delivery === true) { <span class="badge ok">🚚 Livraison possible</span> }
              @if (l.delivery === false) { <span class="badge">Sans livraison</span> }
              @if (l.warranty === true) { <span class="badge ok">🛡️ Garantie</span> }
              @if (l.warranty === false) { <span class="badge">Sans garantie</span> }
            </div>
          }
          <div class="row price-row">
            @if (l.price != null) {
              <span class="price big">{{ l.price | dinar }}</span>
              @if (l.negotiable) { <span class="muted">Prix négociable</span> }
            } @else {
              <span class="price big discuss">Prix à discuter</span>
              <span class="muted" dir="rtl" lang="ar">السوم بالتليفون</span>
            }
          </div>
        </div>

        @if (compatibility(); as c) {
          <div class="notice" [class.warn]="!c.ok">
            <fr-icon [name]="c.ok ? 'check-circle' : 'alert'" [size]="22" />
            <span class="stack">
              <span class="strong">{{ c.text }}</span>
              @if (c.note) { <span class="small">{{ c.note }}</span> }
              <button type="button" class="link small" (click)="openCheck(l)">Changer de voiture</button>
            </span>
          </div>
        } @else if (!isOwner() && l.fits.length) {
          <button type="button" class="btn btn-ghost btn-block" (click)="openCheck(l)">🚗 Compatible avec ma voiture ?</button>
        }
        @if (checkOpen()) {
          <form class="card card-pad stack gap8" (ngSubmit)="saveCheck()">
            <span class="strong">Ta voiture</span>
            <div class="grid-2">
              <select class="input" name="checkMake" [(ngModel)]="checkMake" required aria-label="Marque">
                <option value="" disabled>Marque</option>
                @for (m of checkMakes(); track m) { <option [value]="m">{{ m }}</option> }
              </select>
              <input class="input" name="checkModel" [(ngModel)]="checkModel" placeholder="Modèle (Golf, 208…)" aria-label="Modèle">
            </div>
            <input class="input" type="number" name="checkYear" [(ngModel)]="checkYear" min="1970" max="2100" placeholder="Année (2014)" aria-label="Année">
            <fr-plate-year-input (year)="checkYear = $event" />
            <div class="row gap8">
              <button type="button" class="btn btn-ghost grow" (click)="checkOpen.set(false)">Annuler</button>
              <button type="submit" class="btn btn-primary grow" [disabled]="!checkMake">Vérifier</button>
            </div>
          </form>
        }

        @if (l.fits.length) {
          <div class="row fits">
            <span>🚗</span>
            @for (f of l.fits.slice(0, 3); track $index) {
              <a class="fit" [routerLink]="vehicleLink(f.make, f.model)">{{ f.make }} {{ f.model }}@if (years(f.yearFrom, f.yearTo) !== 'Toutes années') { · {{ years(f.yearFrom, f.yearTo) }} }</a>
            }
            <a class="small see-more" [routerLink]="vehicleLink(l.fits[0].make, l.fits[0].model)">Toutes les pièces →</a>
          </div>
        }
        @if (l.oemReference) {
          <span class="muted">Réf. constructeur : <strong>{{ l.oemReference }}</strong></span>
        }
        <span class="muted small views">📅 Publiée {{ publishedLabel(l.createdAt) }}@if (l.views >= 5) { · 👁 {{ l.views }} vues }</span>

        @if (l.description) {
          <p class="description">{{ l.description }}</p>
        }

        <a class="card card-pad row seller-card" [routerLink]="['/casse', l.seller.id, sellerSlug(l)]">
          @if (l.seller.avatarUrl) {
            <img class="avatar photo" [src]="l.seller.avatarUrl" alt="" width="48" height="48">
          } @else {
            <div class="avatar">{{ initials(l.seller.displayName) }}</div>
          }
          <div class="stack grow">
            <span class="row seller-name">
              {{ l.seller.displayName }}
              @if (l.seller.verified) { <span class="verified"><fr-icon name="check" [size]="11" [stroke]="3.5" /></span> }
            </span>
            <span class="muted small">
              {{ l.seller.sellerType === 'PRO' ? 'Casse / professionnel' : 'Particulier' }} · {{ l.seller.listingsCount }} annonce{{ l.seller.listingsCount > 1 ? 's' : '' }} · {{ l.city }}
            </span>
            @if (sellerProfile(); as p) {
              @if (p.verified || p.fastResponder || p.salesViaFerraille || p.rating) {
                <span class="row trust">
                  @if (p.verified) { <span class="badge ok">✓ Vérifiée</span> }
                  @if (p.fastResponder) { <span class="badge ok">⚡ Répond vite</span> }
                  @if (p.salesViaFerraille) { <span class="badge ok">🤝 {{ p.salesViaFerraille }} vente{{ p.salesViaFerraille > 1 ? 's' : '' }} via Ferraille</span> }
                  @if (p.rating) { <span class="badge">★ {{ p.rating }} ({{ p.reviewsCount }})</span> }
                </span>
              }
            }
          </div>
          <span class="see-shop">Voir tout<fr-icon name="chevron-right" [size]="16" /></span>
        </a>

        @if (contacted() && !isOwner()) {
          <div class="card card-pad row review-nudge">
            <span class="grow small">Tu as contacté <strong>{{ l.seller.displayName }}</strong> ? Aide les autres acheteurs en laissant un avis.</span>
            <a class="btn btn-primary" [routerLink]="['/casse', l.seller.id, sellerSlug(l)]">Laisser un avis</a>
          </div>
        }

        @if (isAdmin()) {
          <div class="card card-pad row admin-tools">
            <span class="small strong admin-label">Modération</span>
            <button type="button" class="btn btn-ghost" (click)="toggleFeatured(l)">{{ l.featured ? 'Retirer de la une' : 'Mettre à la une' }}</button>
            @if (l.status === 'ACTIVE') {
              <button type="button" class="btn btn-ghost danger" (click)="adminArchive(l)">Retirer l'annonce</button>
            }
          </div>
        }

        @if (!isOwner() && l.status === 'ACTIVE') {
          <section class="stack gap8">
            <h2 class="section-title">Contacter le vendeur</h2>
            @if (waNumber(l)) {
              <div class="card card-pad stack gap8 phone-box" [class.inapp]="inApp">
                <span class="small muted">Numéro du vendeur</span>
                <div class="row phone-row">
                  <a class="phone-num" [href]="call(waNumber(l)!)" (click)="track(l, 'appel')">{{ shownPhone(l) }}</a>
                  <button type="button" class="btn btn-ghost" (click)="copyPhone(l)">{{ copied() ? '✅ Copié' : '📋 Copier' }}</button>
                </div>
                @if (inApp) {
                  <span class="small">WhatsApp ne s'ouvre pas&nbsp;? Copie le numéro, ou ouvre cette page dans ton navigateur (menu ⋯ en haut → « Ouvrir dans le navigateur »).</span>
                }
              </div>
            }
            <button type="button" class="btn contact chat-btn" (click)="openChat(l)">
              💬 {{ savedChat() ? 'Reprendre la discussion' : 'Discuter avec le vendeur' }}
            </button>
            <div class="contacts">
              @if (waNumber(l)) {
                <a class="btn contact whatsapp dup" [href]="whatsapp(l)" [attr.target]="inApp ? null : '_blank'" rel="noopener" (click)="track(l, 'whatsapp')">
                  <svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M17.47 14.38c-.3-.15-1.76-.87-2.03-.97-.27-.1-.47-.15-.67.15-.2.3-.77.97-.94 1.17-.17.2-.35.22-.64.07-.3-.15-1.26-.46-2.4-1.48-.89-.79-1.49-1.77-1.66-2.07-.17-.3-.02-.46.13-.61.13-.13.3-.35.45-.52.15-.17.2-.3.3-.5.1-.2.05-.37-.02-.52-.08-.15-.67-1.62-.92-2.22-.24-.58-.49-.5-.67-.51h-.57c-.2 0-.52.07-.79.37-.27.3-1.04 1.02-1.04 2.48 0 1.46 1.07 2.88 1.21 3.08.15.2 2.1 3.2 5.08 4.48.71.31 1.26.49 1.69.63.71.23 1.36.2 1.87.12.57-.09 1.76-.72 2.01-1.41.25-.7.25-1.29.17-1.41-.07-.12-.27-.2-.57-.35zM12.05 21.5h-.01a9.4 9.4 0 0 1-4.8-1.31l-.34-.2-3.57.93.95-3.48-.22-.36a9.38 9.38 0 0 1-1.44-5.01c0-5.19 4.23-9.42 9.43-9.42 2.52 0 4.88.98 6.66 2.76a9.36 9.36 0 0 1 2.76 6.67c0 5.2-4.23 9.42-9.42 9.42zm8.02-17.44A11.27 11.27 0 0 0 12.05.75C5.8.75.72 5.83.72 12.08c0 2 .52 3.95 1.52 5.66L.62 23.25l5.65-1.48a11.3 11.3 0 0 0 5.78 1.47h.01c6.25 0 11.33-5.08 11.33-11.33 0-3.03-1.18-5.87-3.32-8.01z"/></svg>
                  WhatsApp
                </a>
              }
              @if (l.seller.facebookUrl) {
                <a class="btn contact messenger dup" [href]="l.seller.facebookUrl" target="_blank" rel="noopener" (click)="track(l, 'messenger')">
                  <fr-icon name="chat" [size]="20" />Messenger
                </a>
              }
              @if (l.seller.phone || waNumber(l)) {
                <a class="btn contact call dup" [href]="call(l.seller.phone || waNumber(l)!)" (click)="track(l, 'appel')">
                  <fr-icon name="phone" [size]="20" />Appeler
                </a>
              }
              <button type="button" class="btn contact offer-btn" (click)="openOffer()">
                <fr-icon name="cash" [size]="20" />Proposer un prix
              </button>
            </div>
            <fr-order-form [listingId]="l.id" [title]="l.title" [price]="l.price" />
            @if (relay() && !messageOpen() && !isOwner()) {
              <div class="card card-pad stack gap8 relay">
                <span class="strong">Le vendeur ne répond pas, ou WhatsApp ne s'est pas ouvert ?</span>
                <span class="small">Laisse ton numéro : on te met en relation avec lui rapidement.</span>
                <button type="button" class="btn btn-primary" (click)="openRelay()">Laisser mon numéro</button>
              </div>
            }
            @if (messageOpen()) {
              @if (messageSent()) {
                <div class="card card-pad sent row">
                  <fr-icon name="check-circle" class="green" />
                  <span>{{ offerMode() ? 'Offre envoyée !' : 'Message envoyé !' }} Le vendeur va te recontacter sur ton téléphone.</span>
                </div>
              } @else {
                <form class="card card-pad stack gap8 msg-form" id="message-form" (ngSubmit)="sendMessage(l)">
                  <label class="small strong" for="mname">Ton nom</label>
                  <input id="mname" class="input" name="name" [(ngModel)]="msgName" required maxlength="80" autocomplete="name">
                  <label class="small strong" for="mphone">{{ chatMode() ? 'Ton téléphone (si le vendeur préfère t\'appeler)' : 'Ton téléphone (le vendeur te répond dessus)' }}</label>
                  <input id="mphone" class="input" name="phone" type="tel" [(ngModel)]="msgPhone" required maxlength="30" autocomplete="tel" placeholder="20 123 456">
                  @if (offerMode()) {
                    <label class="small strong" for="moffer">Ton prix (DT)</label>
                    <input id="moffer" class="input" name="offer" type="number" inputmode="numeric" min="0" step="1" [(ngModel)]="msgOffer" required placeholder="Ex. 250">
                  }
                  @if (chatMode()) {
                    <div class="chips">
                      @for (q of chatQuick; track q) {
                        <button type="button" class="chip" (click)="msgBody = q">{{ q }}</button>
                      }
                    </div>
                  }
                  <label class="small strong" for="mbody">Message</label>
                  <textarea id="mbody" class="input" name="body" [(ngModel)]="msgBody" required maxlength="1000" rows="3"></textarea>
                  @if (messageError()) { <div class="error">{{ messageError() }}</div> }
                  <button type="submit" class="btn btn-primary" [disabled]="messageBusy()">{{ messageBusy() ? 'Envoi…' : (offerMode() ? 'Envoyer mon offre' : chatMode() ? '💬 Commencer la discussion' : 'Envoyer au vendeur') }}</button>
                </form>
              }
            }
          </section>
        }

        @if (!isOwner()) {
          @if (requestOpen()) {
            <fr-quick-request [presetMake]="l.fits[0]?.make ?? null" [presetModel]="l.fits[0]?.model ?? null"
                              headline="Ce n’est pas la bonne pièce ? Demande-la aux vendeurs" />
          } @else {
            <button type="button" class="btn btn-ghost btn-block line-btn" (click)="requestOpen.set(true)">🔎 Pas la bonne pièce ? Demande-la aux vendeurs</button>
          }
        }

        @if (similar().length) {
          <section class="similar stack" aria-labelledby="similar-title">
            <h2 id="similar-title" class="section-title">Pièces similaires</h2>
            <div class="similar-row">
              @for (s of similar(); track s.id) { <fr-listing-card [listing]="s" /> }
            </div>
          </section>
        }

        @if (l.status === 'ACTIVE') {
          <button type="button" class="btn btn-ghost btn-block line-btn" (click)="sharing.set(true)">
            <fr-icon name="share" [size]="18" />{{ isOwner() ? 'Partager mon annonce (statut WhatsApp, groupes)' : 'Partager cette pièce' }}
          </button>
        }

        @if (canManage() && l.status === 'ACTIVE') {
          <div class="card card-pad stack manage">
            @if (!managing()) {
              <button type="button" class="btn btn-ghost" (click)="startManage(l)">📷 Gérer les photos ({{ l.photos.length }}/8)</button>
            } @else {
              <span class="strong">Photos de l'annonce</span>
              <span class="muted small">La première photo est celle que les clients voient en premier. Jusqu'à 8 photos.</span>
              <div class="mphotos">
                @for (p of draftPhotos(); track p; let i = $index) {
                  <div class="mphoto">
                    <img [frPhoto]="p" variant="t" alt="">
                    <button type="button" class="mx" (click)="removeDraft(i)" [attr.aria-label]="'Retirer la photo ' + (i + 1)">×</button>
                    @if (i > 0) {
                      <button type="button" class="mfirst" (click)="makeFirst(i)">Mettre en 1ʳᵉ</button>
                    } @else {
                      <span class="mfirst on">1ʳᵉ photo</span>
                    }
                  </div>
                }
                @if (draftPhotos().length < 8) {
                  <label class="madd" [class.busy]="uploading()">
                    <input type="file" accept="image/*" multiple hidden (change)="addDraft($event)" [disabled]="uploading()">
                    <fr-icon name="camera" [size]="24" />
                    <span>{{ uploading() ? 'Envoi…' : 'Ajouter' }}</span>
                  </label>
                }
              </div>
              @if (manageError()) { <div class="error">{{ manageError() }}</div> }
              <div class="row gap8">
                <button type="button" class="btn btn-primary grow" [disabled]="saving() || uploading() || !draftPhotos().length" (click)="savePhotos(l)">{{ saving() ? 'Enregistrement…' : 'Enregistrer' }}</button>
                <button type="button" class="btn btn-ghost" (click)="managing.set(false)">Annuler</button>
              </div>
            }
          </div>
        }
        <div class="row protect small">
          <fr-icon name="shield" class="green" [size]="16" />
          <span class="muted"><strong class="ink">Conseils :</strong> vérifie la pièce (référence, état) avant de payer, privilégie la remise en main propre ou le paiement à la livraison, et ne verse jamais d'acompte à un inconnu.</span>
        </div>
      </div>
      </div>

      @if (isOwner()) {
        <div class="bottom-bar wide">
          <a class="btn btn-ghost grow" routerLink="/mes-annonces">C'est ton annonce · {{ l.views }} vues</a>
        </div>
      } @else if (l.status === 'ACTIVE') {
        <div class="bottom-bar wide mobile-only">
          <button type="button" class="btn contact chat-btn grow" (click)="openChat(l)">💬 {{ savedChat() ? 'Reprendre' : 'Discuter' }}</button>
          @if (waNumber(l)) {
            <a class="btn contact whatsapp grow" [href]="whatsapp(l)" [attr.target]="inApp ? null : '_blank'" rel="noopener" (click)="track(l, 'whatsapp')">WhatsApp</a>
          }
          @if (l.seller.facebookUrl) {
            <a class="btn contact messenger icon-only" [href]="l.seller.facebookUrl" target="_blank" rel="noopener" (click)="track(l, 'messenger')" aria-label="Écrire sur Messenger"><fr-icon name="chat" [size]="20" /></a>
          }
          @if (l.seller.phone || waNumber(l)) {
            <a class="btn btn-ghost icon-only" [href]="call(l.seller.phone || waNumber(l)!)" (click)="track(l, 'appel')" aria-label="Appeler le vendeur"><fr-icon name="phone" [size]="20" /></a>
          }
        </div>
      }
    } @else if (!error()) {
      <div class="page"><div class="empty">Chargement…</div></div>
    }
  `,
  styles: `
    .similar { gap: 10px; margin-top: 8px; }
    .similar-row { display: grid; grid-auto-flow: column; grid-auto-columns: minmax(160px, 46%); gap: 12px; overflow-x: auto; scroll-snap-type: x mandatory; padding-bottom: 6px; -webkit-overflow-scrolling: touch; }
    .similar-row > * { scroll-snap-align: start; }
    @media (min-width: 640px) { .similar-row { grid-auto-columns: 200px; } }
    .published { background: var(--green-soft); border: 1.5px solid var(--green); }
    .services { gap: 6px; flex-wrap: wrap; margin: 6px 0; }
    .phone-box { padding: 12px 14px; }
    .phone-box.inapp { background: #fff8e6; border: 1px solid #f1d58a; }
    .phone-row { gap: 10px; align-items: center; justify-content: space-between; }
    .phone-num { font-size: 22px; font-weight: 800; letter-spacing: .5px; color: inherit; text-decoration: none; }
    .chat-btn { width: 100%; background: #0e3b2e; color: #fff; font-weight: 800; font-size: 16px; justify-content: center; }
    .chat-icon { font-size: 20px; }
    .wanted { border: 2px solid #f0b429; background: #fff8e6; }
    .buyers { border: 2px solid var(--green); }
    .buyers .rtl { direction: rtl; text-align: right; }
    .buyer { gap: 4px; padding: 10px 0; border-top: 1px solid var(--line-soft); }
    .buyer .tag { display: inline-block; background: var(--green); color: #fff; border-radius: 6px; padding: 1px 6px; margin-right: 6px; font-size: 12px; font-weight: 700; }
    .buyer .tag.soft { background: var(--line-soft); color: var(--ink-2); }
    .bottom-bar .chat-btn { width: auto; font-size: 15px; }
    .chips { display: flex; gap: 6px; flex-wrap: wrap; }
    .chip { border: 1px solid var(--line); background: var(--white); border-radius: 999px; padding: 6px 12px; font-size: 14px; cursor: pointer; }
    .relay { margin-top: 10px; background: #fff8e6; border: 1px solid #f1d58a; }
    a.spec { color: var(--ink); font-weight: 400; }
    .see-more { color: var(--green); font-weight: 600; margin-top: 4px; }
    .share-box { gap: 10px; }
    .overlay { position: fixed; inset: 0; background: rgba(0, 0, 0, 0.6); z-index: 100; display: flex; align-items: center; justify-content: center; padding: 16px; }
    .sheet { background: var(--white); border-radius: 20px; padding: 14px; gap: 12px; max-width: 440px; width: 100%; max-height: 92vh; }
    .preview { width: 100%; max-height: 64vh; object-fit: contain; border-radius: 12px; }
    .sheet-actions { gap: 8px; flex-wrap: wrap; }
    .seller-card { color: var(--ink); font-weight: 400; }
    .trust { gap: 4px; flex-wrap: wrap; margin-top: 4px; }
    .see-shop { color: var(--green); font-weight: 600; font-size: 13px; display: inline-flex; align-items: center; gap: 2px; flex-shrink: 0; }
    .review-nudge { gap: 12px; border-color: var(--green); background: var(--green-soft); flex-wrap: wrap; }
    .admin-tools { gap: 8px; flex-wrap: wrap; }
    .admin-label { flex-basis: 100%; }
    .admin-tools .btn { height: 40px; font-size: 13px; }
    .strong { font-weight: 700; }
    .danger { color: var(--danger); }
    .views { display: inline-flex; align-items: center; gap: 6px; }
    .hero { height: 330px; position: relative; display: flex; align-items: center; justify-content: center; overflow: hidden; }
    .slides { position: absolute; inset: 0; display: flex; overflow-x: auto; scroll-snap-type: x mandatory; scrollbar-width: none; }
    .slides::-webkit-scrollbar { display: none; }
    .slide { flex: 0 0 100%; height: 100%; scroll-snap-align: center; display: flex; align-items: center; justify-content: center; }
    .slide img { width: 100%; height: 100%; object-fit: contain; }
    .counter { position: absolute; right: 16px; bottom: 34px; background: rgba(14, 59, 46, 0.85); color: #fff; font-size: 13px; font-weight: 700; padding: 5px 11px; border-radius: 999px; }
    .nav { position: absolute; top: 50%; transform: translateY(-50%); width: 40px; height: 40px; border-radius: 50%; border: 0; background: rgba(255, 255, 255, 0.92); color: var(--forest); display: flex; align-items: center; justify-content: center; cursor: pointer; box-shadow: 0 2px 8px rgba(0, 0, 0, 0.15); }
    .nav:disabled { opacity: 0; pointer-events: none; }
    .nav.prev { left: 12px; }
    .nav.next { right: 12px; }
    .nav.next fr-icon { transform: rotate(180deg); }
    .manage { gap: 10px; margin-bottom: 14px; }
    .mphotos { display: grid; grid-template-columns: repeat(auto-fill, minmax(96px, 1fr)); gap: 10px; }
    .mphoto { position: relative; aspect-ratio: 1; border-radius: 14px; overflow: hidden; background: var(--white); border: 1px solid var(--line); }
    .mphoto img { width: 100%; height: 100%; object-fit: cover; }
    .mx { position: absolute; top: 4px; right: 4px; width: 28px; height: 28px; border-radius: 50%; border: 0; background: rgba(0, 0, 0, 0.6); color: #fff; font-size: 18px; line-height: 1; cursor: pointer; }
    .mfirst { position: absolute; left: 4px; right: 4px; bottom: 4px; border: 0; border-radius: 8px; background: rgba(255, 255, 255, 0.92); color: var(--forest); font-size: 11px; font-weight: 700; padding: 4px 0; cursor: pointer; text-align: center; }
    .mfirst.on { background: var(--green); color: #fff; cursor: default; }
    .madd { aspect-ratio: 1; border-radius: 14px; border: 1.5px dashed #9fb3a6; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px; color: var(--green); font-weight: 700; font-size: 13px; cursor: pointer; }
    .madd.busy { opacity: 0.6; }
    .thumbs { display: flex; gap: 8px; overflow-x: auto; padding: 2px 0 14px; scrollbar-width: none; }
    .thumbs::-webkit-scrollbar { display: none; }
    .thumb { flex: 0 0 64px; height: 64px; padding: 0; border-radius: 12px; overflow: hidden; border: 2px solid transparent; background: var(--white); cursor: pointer; }
    .thumb.on { border-color: var(--green); }
    .thumb img { width: 100%; height: 100%; object-fit: cover; }
    .hero-actions { position: absolute; top: 20px; left: 20px; right: 20px; }
    .hero-actions .icon-btn { border: 0; }
    .dots { position: absolute; bottom: 40px; display: flex; gap: 6px; }
    .dots button { width: 8px; height: 8px; padding: 0; border: 0; border-radius: 4px; background: rgba(14, 59, 46, 0.3); cursor: pointer; }
    .dots button.on { width: 20px; background: var(--forest); }
    .sheet { margin-top: -24px; position: relative; background: var(--ground); border-radius: 28px 28px 0 0; padding-top: 22px; }
    .sheet.page { max-height: none; }
    .gap8 { gap: 8px; }
    .tags { gap: 6px; }
    .small-chip { height: 28px; font-size: 12px; cursor: default; }
    .chip.chip-dark { background: var(--forest); border-color: var(--forest); color: var(--white); }
    .title { font-size: 24px; line-height: 1.2; }
    .price-row { align-items: baseline; }
    .big { font-size: 30px; color: var(--green); }
    .discuss { font-size: 24px; }
    .strong { font-size: 14px; font-weight: 600; }
    .notice.warn { background: var(--warn-soft); color: var(--warn); }
    .spec { padding: 10px 12px; display: flex; flex-direction: column; gap: 2px; border-radius: 14px; }
    .spec-value { font-size: 14px; font-weight: 600; }
    .description { margin: 0; font-size: 14px; line-height: 1.55; color: var(--ink-2); white-space: pre-line; }
    .avatar { width: 48px; height: 48px; border-radius: 14px; background: var(--forest); color: var(--lime); display: flex; align-items: center; justify-content: center; font-family: var(--display); font-weight: 700; font-size: 18px; flex-shrink: 0; }
    .seller-name { gap: 6px; font-size: 15px; font-weight: 700; }
    .verified { width: 18px; height: 18px; border-radius: 50%; background: var(--green); color: var(--white); display: inline-flex; align-items: center; justify-content: center; }
    .contacts { display: grid; grid-template-columns: repeat(auto-fit, minmax(140px, 1fr)); gap: 10px; }
    .fits { gap: 6px; flex-wrap: wrap; align-items: center; font-size: 14px; }
    .fit { padding: 6px 12px; border-radius: 999px; background: var(--white); border: 1px solid var(--line); color: var(--ink); font-weight: 600; }
    .line-btn { justify-content: center; gap: 8px; }
    @media (max-width: 899px) { .contact.dup { display: none; } }
    .contact { color: #fff; }
    .contact:hover { color: #fff; }
    .whatsapp { background: #25d366; color: #fff; }
    .whatsapp:hover { background: #1ebe5b; }
    .messenger { background: #0084ff; }
    .messenger:hover { background: #0077e6; }
    .call { background: var(--forest); }
    .message { background: var(--ink); border: 0; cursor: pointer; }
    .sent { gap: 10px; align-items: center; }
    .msg-form { gap: 6px; }
    .title-row { align-items: flex-start; gap: 10px; }
    .fav-btn { flex-shrink: 0; width: 46px; height: 46px; border-radius: 50%; border: 1.5px solid var(--line); background: var(--white); color: var(--ink-2); display: flex; align-items: center; justify-content: center; cursor: pointer; }
    .fav-btn.on { color: var(--danger); border-color: var(--danger); background: #fdecec; }
    :host ::ng-deep .fav-btn.on svg { fill: currentColor; }
    .fav-note { color: var(--green); font-weight: 600; }
    .offer-btn { background: var(--green); border: 0; cursor: pointer; }
    .photo { object-fit: cover; padding: 0; }
    .icon-only { width: 54px; padding: 0; flex-shrink: 0; }
    .carrier { padding: 12px 14px; border-bottom: 1px solid var(--line-soft); }
    .carrier:last-child { border-bottom: 0; }
    .carrier-icon { width: 36px; height: 36px; border-radius: 10px; background: var(--warn-soft); color: var(--warn); display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
    .carrier-icon.aramex { background: var(--danger-soft); color: var(--danger); }
    .protect { align-items: flex-start; }
    .green { color: var(--green); }
    .ink { color: var(--ink); }
    .lime { color: var(--lime); }
    @media (min-width: 900px) {
      .detail { max-width: 1240px; margin: 0 auto; padding: 32px 32px 140px; display: grid; grid-template-columns: minmax(0, 1.15fr) minmax(0, 1fr); gap: 40px; align-items: start; }
      .hero { height: 560px; border-radius: 28px; position: sticky; top: 104px; }
      .sheet { margin: 0; border-radius: 0; padding: 0 0 40px; max-width: none; background: transparent; }
      .title { font-size: 32px; }
      .big { font-size: 36px; }
    }
  `,
})
export class ListingDetailPage implements OnInit, OnChanges {
  @Input() id!: string;
  @Input() slug?: string;

  private readonly api = inject(ApiService);
  private readonly favorites = inject(FavoritesService);
  private readonly seo = inject(SeoService);
  private readonly pixel = inject(MetaPixelService);
  private readonly followUps = inject(FollowUpService);
  private readonly auth = inject(AuthService);
  private readonly garage = inject(GarageService);
  private readonly router = inject(Router);
  private readonly location = inject(Location);
  private readonly chats = inject(ChatService);

  readonly listing = signal<ListingDetail | null>(null);
  readonly sellerProfile = signal<SellerProfile | null>(null);
  readonly similar = signal<ListingSummary[]>([]);
  readonly error = signal<string | null>(null);
  readonly photoIndex = signal(0);
  readonly managing = signal(false);
  readonly draftPhotos = signal<string[]>([]);
  readonly uploading = signal(false);
  readonly saving = signal(false);
  readonly manageError = signal<string | null>(null);
  readonly canManage = computed(() => {
    const l = this.listing();
    if (!l) {
      return false;
    }
    return this.isOwner() || this.auth.user()?.role === 'ADMIN' || (!this.auth.isLoggedIn() && !!guestToken() && guestListings().includes(l.id));
  });

  startManage(l: ListingDetail): void {
    this.draftPhotos.set([...l.photos]);
    this.manageError.set(null);
    this.managing.set(true);
  }

  removeDraft(i: number): void {
    this.draftPhotos.update((p) => p.filter((_, k) => k !== i));
  }

  makeFirst(i: number): void {
    this.draftPhotos.update((p) => [p[i], ...p.filter((_, k) => k !== i)]);
  }

  addDraft(event: Event): void {
    const input = event.target as HTMLInputElement;
    const files = Array.from(input.files ?? []).slice(0, 8 - this.draftPhotos().length);
    input.value = '';
    if (!files.length) {
      return;
    }
    this.uploading.set(true);
    this.manageError.set(null);
    const token = guestToken();
    const upload$ = !this.auth.isLoggedIn() && token ? this.api.quickUpload(token, files) : this.api.uploadPhotos(files);
    upload$.subscribe({
      next: (urls) => {
        this.draftPhotos.update((p) => [...p, ...urls].slice(0, 8));
        this.uploading.set(false);
      },
      error: (e) => {
        this.manageError.set(errorMessage(e));
        this.uploading.set(false);
      },
    });
  }

  savePhotos(l: ListingDetail): void {
    this.saving.set(true);
    this.manageError.set(null);
    const token = guestToken();
    const save$ = !this.auth.isLoggedIn() && token
      ? this.api.quickUpdatePhotos(token, l.id, this.draftPhotos())
      : this.api.updateListingPhotos(l.id, this.draftPhotos());
    save$.subscribe({
      next: (r) => {
        this.saving.set(false);
        this.managing.set(false);
        this.photoIndex.set(0);
        this.listing.set({ ...l, photos: r.photos });
        this.slidesRef?.nativeElement.scrollTo({ left: 0 });
      },
      error: (e) => {
        this.manageError.set(errorMessage(e));
        this.saving.set(false);
      },
    });
  }
  @ViewChild('slides') private slidesRef?: ElementRef<HTMLDivElement>;

  onSlide(): void {
    const el = this.slidesRef?.nativeElement;
    if (!el || !el.clientWidth) {
      return;
    }
    const i = Math.round(el.scrollLeft / el.clientWidth);
    if (i !== this.photoIndex()) {
      this.photoIndex.set(i);
    }
  }

  goTo(i: number): void {
    const count = this.listing()?.photos.length ?? 0;
    const index = Math.max(0, Math.min(i, count - 1));
    this.photoIndex.set(index);
    const el = this.slidesRef?.nativeElement;
    if (el) {
      el.scrollTo({ left: index * el.clientWidth, behavior: 'smooth' });
    }
  }

  readonly meta = computed(() => categoryMeta(this.listing()!.category));

  publishedLabel(createdAt: string): string {
    const date = new Date(createdAt);
    const now = new Date();
    const day = (d: Date) => new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime();
    const diff = Math.round((day(now) - day(date)) / 86400000);
    const time = date.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
    if (diff <= 0) {
      return `aujourd'hui à ${time}`;
    }
    if (diff === 1) {
      return `hier à ${time}`;
    }
    return `le ${date.toLocaleDateString('fr-FR', { day: '2-digit', month: '2-digit', year: 'numeric' })}`;
  }
  readonly condition = computed(() => conditionLabel(this.listing()!.condition));
  readonly isOwner = computed(() => this.auth.user()?.id === this.listing()?.seller.id);
  readonly wanted = signal<WantedForListing[]>([]);
  readonly checkOpen = signal(false);
  readonly checkMakes = signal<string[]>(MAKES);
  checkMake = '';
  checkModel = '';
  checkYear: number | null = null;

  openCheck(l: ListingDetail): void {
    const v = this.garage.vehicle();
    const fit = l.fits[0];
    this.checkMakes.set([...new Set([...l.fits.map((f) => f.make), ...MAKES])]);
    this.checkMake = v?.make ?? fit?.make ?? '';
    this.checkModel = v?.model ?? fit?.model ?? '';
    this.checkYear = v?.year ?? null;
    this.checkOpen.set(true);
  }

  saveCheck(): void {
    const v = this.garage.vehicle();
    this.garage.set({ make: this.checkMake, model: this.checkModel.trim() || undefined, year: this.checkYear ?? undefined, vin: v?.vin });
    this.checkOpen.set(false);
  }
  readonly wantedSame = computed(() => this.wanted().filter((w) => w.samePart).length);

  readonly compatibility = computed(() => {
    const v = this.garage.vehicle();
    const l = this.listing();
    if (!v || !l) {
      return null;
    }
    const sameName = (a: string, b: string) => {
      const x = a.toLowerCase().trim();
      const y = b.toLowerCase().trim();
      return x === y || x.split(/\s+/)[0] === y.split(/\s+/)[0];
    };
    const label = this.garage.label(v);
    const carFits = l.fits.filter((f) => f.make.toLowerCase() === v.make.toLowerCase() && (!v.model || sameName(f.model, v.model)));
    if (!carFits.length) {
      return { ok: false, text: `Non indiquée compatible avec ta ${label}`, note: 'Demande au vendeur avant d’acheter.' };
    }
    if (!v.year) {
      return { ok: true, text: `Prévue pour ta ${label}`, note: 'Ajoute l’année ou ta plaque pour vérifier la génération.' };
    }
    const dated = carFits.filter((f) => f.yearFrom || f.yearTo);
    if (!dated.length) {
      return { ok: true, text: `Même modèle que ta ${label}`, note: 'Le vendeur n’a pas indiqué les années : vérifie la génération avec lui.' };
    }
    const ok = dated.some((f) => (!f.yearFrom || f.yearFrom <= v.year!) && (!f.yearTo || f.yearTo >= v.year!));
    return ok
      ? { ok: true, text: `Compatible avec ta ${label}`, note: '' }
      : { ok: false, text: `Années différentes de ta ${label}`, note: `Prévue pour ${dated.map((f) => this.years(f.yearFrom, f.yearTo)).join(', ')}.` };
  });
  ngOnInit(): void {
    this.load();
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['id'] && !changes['id'].firstChange) {
      this.listing.set(null);
      this.sellerProfile.set(null);
      this.error.set(null);
      this.similar.set([]);
      this.requestOpen.set(false);
      this.messageOpen.set(false);
      this.messageSent.set(false);
      this.managing.set(false);
      this.sharing.set(false);
      this.load();
    }
  }

  private loadWanted(l: ListingDetail): void {
    this.wanted.set([]);
    const me = this.auth.user();
    if (!me || l.status !== 'ACTIVE' || this.looksWanted(l) || (me.id !== l.seller.id && me.role !== 'ADMIN')) {
      return;
    }
    this.api.wantedForListing(l.id).subscribe({ next: (list) => this.wanted.set(list), error: () => this.wanted.set([]) });
  }

  wantedWa(w: WantedForListing, l: ListingDetail): string {
    const car = `${w.make} ${w.model}${w.year ? ' ' + w.year : ''}`;
    const link = `${location.origin}/piece/${l.id}/${l.slug}`;
    const text = w.samePart
      ? `Bonjour ${w.buyerName}, j'ai vu votre demande sur Ferraille : ${car} — « ${w.description} ». J'ai la pièce, la voici : ${link}`
      : `Bonjour ${w.buyerName}, j'ai vu votre demande sur Ferraille : ${car} — « ${w.description} ». J'ai des pièces pour cette voiture, par exemple : ${link}`;
    return whatsappLink(w.whatsapp || w.phone || '', text);
  }

  private load(): void {
    const id = Number(this.id);
    this.api.similarListings(id).subscribe({ next: (list) => this.similar.set(list), error: () => this.similar.set([]) });
    this.api.listing(id).subscribe({
      next: (l) => {
        this.photoIndex.set(0);
        this.listing.set(l);
        this.api.seller(l.seller.id).subscribe({ next: (p) => this.sellerProfile.set(p), error: () => undefined });
        this.pixel.viewContent(l.id, l.title, l.price);
        this.savedChat.set(this.chats.savedFor(l.id));
        if (this.slug !== l.slug) {
          this.location.replaceState(`/piece/${l.id}/${l.slug}`);
        }
        this.updateSeo(l);
        this.loadWanted(l);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.seo.set({ title: `Pièce introuvable | ${SITE_NAME}`, noindex: true });
      },
    });
  }

  private updateSeo(l: ListingDetail): void {
    const meta = categoryMeta(l.category);
    const path = `/piece/${l.id}/${l.slug}`;
    const price = l.price === null ? 'Prix à discuter' : `${Number(l.price).toLocaleString('fr-FR', { maximumFractionDigits: 3 })} DT`;
    const vehicles = l.fits
      .slice(0, 3)
      .map((f) => `${f.make} ${f.model}`)
      .join(', ');
    const name = l.title.replace(/\s+/g, ' ').trim();
    const capName = name.charAt(0).toUpperCase() + name.slice(1);
    const place = (l.city || '').trim() || 'Tunisie';
    const rawDescription =
      `${capName} d'occasion à ${place} : ${price}${l.negotiable && l.price != null ? ', négociable' : ''}. ${l.condition === 'TRES_BON' || l.condition === 'BON' ? conditionLabel(l.condition) + ' état' : conditionLabel(l.condition)}. ` +
      (vehicles ? `Compatible ${vehicles}. ` : '') +
      'Contacte le vendeur sur WhatsApp, sans commission.';
    const description = rawDescription.length <= 160 ? rawDescription : rawDescription.slice(0, 159).trim() + '…';
    const condition =
      l.condition === 'NEUF'
        ? 'https://schema.org/NewCondition'
        : l.condition === 'POUR_PIECES'
          ? 'https://schema.org/DamagedCondition'
          : 'https://schema.org/UsedCondition';
    this.seo.set({
      title: `${capName}${missingCar(name, l.fits[0]?.make, l.fits[0]?.model)} occasion ${place} | ${price} | ${SITE_NAME}`,
      description,
      path,
      image: l.photos[0],
      type: 'product',
      jsonLd: [
        {
          '@type': 'Product',
          name: l.title,
          url: this.seo.origin + path,
          sku: `FR-${l.id}`,
          ...(l.oemReference ? { mpn: l.oemReference } : {}),
          image: l.photos.map((p) => this.seo.absolute(p)),
          description: l.description || description,
          category: `Pièces auto > ${meta.label}`,
          itemCondition: condition,
          ...(l.fits[0] ? { brand: { '@type': 'Brand', name: l.fits[0].make } } : {}),
          ...(l.price != null && Number(l.price) > 0
            ? {
                offers: {
            '@type': 'Offer',
            url: this.seo.origin + path,
            price: Number(l.price).toFixed(3),
            priceCurrency: 'TND',
            itemCondition: condition,
            availability: l.status === 'ACTIVE' ? 'https://schema.org/InStock' : 'https://schema.org/SoldOut',
            areaServed: 'TN',
            seller: { '@type': l.seller.sellerType === 'PRO' ? 'Organization' : 'Person', name: l.seller.displayName },
          },
              }
            : {}),
        },
        {
          '@type': 'BreadcrumbList',
          itemListElement: [
            { '@type': 'ListItem', position: 1, name: 'Accueil', item: `${this.seo.origin}/` },
            { '@type': 'ListItem', position: 2, name: meta.label, item: `${this.seo.origin}/pieces/${meta.slug}` },
            { '@type': 'ListItem', position: 3, name: l.title, item: this.seo.origin + path },
          ],
        },
      ],
    });
  }

  years(from?: number | null, to?: number | null): string {
    if (!from && !to) {
      return 'Toutes années';
    }
    return `${from ?? '…'}–${to ?? '…'}`;
  }

  initials(name: string): string {
    return name
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((w) => w[0]!.toUpperCase())
      .join('');
  }

  back(): void {
    if (window.history.length > 1) {
      this.location.back();
    } else {
      this.router.navigateByUrl('/');
    }
  }

  shareSource(): string {
    if (this.isAdmin()) {
      return 'ferraille';
    }
    return this.isOwner() ? 'vendeur' : 'partage';
  }

  share(l: ListingDetail): void {
    const caption = buildShareCaption(l, `${this.seo.origin}/piece/${l.id}/${l.slug}?src=${this.shareSource()}-app`);
    if (navigator.share) {
      navigator.share({ text: caption }).catch(() => undefined);
    } else {
      navigator.clipboard?.writeText(caption);
    }
  }

  readonly inApp = inAppBrowser();
  readonly copied = signal(false);

  whatsapp(l: ListingDetail): string {
    const url = `${this.seo.origin}/piece/${l.id}/${l.slug}`;
    const text = `Bonjour, je suis intéressé par votre annonce « ${l.title} » sur Ferraille : ${url}`;
    return this.inApp
      ? whatsappAppLink(this.waNumber(l) ?? '', text)
      : whatsappLink(this.waNumber(l) ?? '', text);
  }

  shownPhone(l: ListingDetail): string {
    return displayPhone(this.waNumber(l) ?? '');
  }

  copyPhone(l: ListingDetail): void {
    const value = this.shownPhone(l).replace(/\s/g, '');
    const done = () => {
      this.copied.set(true);
      setTimeout(() => this.copied.set(false), 2500);
    };
    if (navigator.clipboard?.writeText) {
      navigator.clipboard.writeText(value).then(done, () => this.copyFallback(value, done));
    } else {
      this.copyFallback(value, done);
    }
    this.track(l, 'appel');
  }

  private copyFallback(value: string, done: () => void): void {
    const area = document.createElement('textarea');
    area.value = value;
    area.setAttribute('readonly', '');
    area.style.position = 'fixed';
    area.style.opacity = '0';
    document.body.appendChild(area);
    area.select();
    try {
      document.execCommand('copy');
      done();
    } finally {
      document.body.removeChild(area);
    }
  }

  waNumber(l: ListingDetail): string | undefined {
    return l.seller.whatsapp || l.seller.phone || undefined;
  }

  call(phone: string): string {
    return phoneLink(phone);
  }

  readonly imageBusy = signal(false);
  readonly sharing = signal(false);
  readonly requestOpen = signal(false);
  readonly justPublished = signal(typeof location !== 'undefined' && new URLSearchParams(location.search).has('publiee'));
  readonly imageUrl = signal<string | null>(null);
  private imageBlob: Blob | null = null;

  vehicleLink(make: string, model: string): string[] {
    const m = slugify(make);
    const mo = slugify(model);
    return mo && model.trim().length >= 2 ? ['/pieces-auto', m, mo] : ['/pieces-auto', m];
  }

  shareText(l: ListingDetail): string {
    const price = l.price === null ? 'prix à discuter' : `${Math.round(l.price)} DT`;
    return `${l.title} — ${price}, ${l.city}. Dispo sur Ferraille 🔧`;
  }

  canShareFiles(): boolean {
    if (!this.imageBlob || typeof navigator.canShare !== 'function') {
      return false;
    }
    return navigator.canShare({ files: [new File([this.imageBlob], 'ferraille.jpg', { type: 'image/jpeg' })] });
  }

  makeImage(l: ListingDetail): void {
    this.imageBusy.set(true);
    buildListingImage(l, `ferraille-tn.com/piece/${l.id}`)
      .then((blob) => {
        this.imageBlob = blob;
        this.imageUrl.set(URL.createObjectURL(blob));
      })
      .catch(() => this.error.set("Impossible de créer l'image."))
      .finally(() => this.imageBusy.set(false));
  }

  shareImage(l: ListingDetail): void {
    if (!this.imageBlob) {
      return;
    }
    const file = new File([this.imageBlob], `ferraille-${l.id}.jpg`, { type: 'image/jpeg' });
    navigator
      .share({ files: [file], text: `${this.shareText(l)}\nhttps://ferraille-tn.com/piece/${l.id}?src=image` })
      .catch(() => undefined);
  }

  closeImage(): void {
    const url = this.imageUrl();
    if (url) {
      URL.revokeObjectURL(url);
    }
    this.imageUrl.set(null);
    this.imageBlob = null;
  }

  readonly messageOpen = signal(false);
  readonly messageSent = signal(false);
  readonly messageBusy = signal(false);
  readonly messageError = signal<string | null>(null);
  msgName = '';
  msgPhone = '';
  msgBody = 'Bonjour, cette pièce est toujours disponible ?';

  readonly offerMode = signal(false);
  msgOffer: number | null = null;
  readonly favoriteTick = signal(0);
  readonly favoriteNote = signal<string | null>(null);

  isFavorite(): boolean {
    this.favoriteTick();
    const l = this.listing();
    return !!l && this.favorites.has(l.id);
  }

  toggleFavorite(l: ListingDetail): void {
    this.favorites.toggle(l.id).subscribe({
      next: (added) => {
        this.favoriteTick.update((n) => n + 1);
        this.favoriteNote.set(added ? 'Ajoutée à tes favoris, le vendeur est prévenu.' : 'Retirée de tes favoris.');
      },
      error: () => this.favoriteTick.update((n) => n + 1),
    });
    this.favoriteTick.update((n) => n + 1);
  }

  readonly relay = signal(false);

  readonly chatMode = signal(false);
  readonly savedChat = signal<SavedChat | null>(null);
  readonly chatQuick = ['Bonjour, la pièce est toujours disponible ?', 'C’est quoi le dernier prix ?', 'Tu peux m’envoyer des photos ?', 'Vous êtes où ?'];

  openChat(l: ListingDetail): void {
    const saved = this.chats.savedFor(l.id);
    if (saved) {
      void this.router.navigate(['/discussion', saved.id], { queryParams: { k: saved.k } });
      return;
    }
    const buyer = this.chats.buyer();
    if (!this.msgName && buyer.name) {
      this.msgName = buyer.name;
    }
    if (!this.msgPhone && buyer.phone) {
      this.msgPhone = buyer.phone;
    }
    this.offerMode.set(false);
    this.msgOffer = null;
    this.messageSent.set(false);
    this.chatMode.set(true);
    this.msgBody = 'Bonjour, la pièce est toujours disponible ?';
    this.openMessage(false);
  }

  openRelay(): void {
    this.chatMode.set(false);
    this.offerMode.set(false);
    this.msgOffer = null;
    this.messageSent.set(false);
    this.msgBody = 'Je n’ai pas réussi à joindre le vendeur. Rappelez-moi s’il vous plaît, la pièce m’intéresse.';
    this.openMessage(false);
  }

  openOffer(): void {
    this.chatMode.set(false);
    this.offerMode.set(true);
    this.messageSent.set(false);
    this.msgBody = 'Bonjour, je vous propose ce prix pour cette pièce. Elle est toujours disponible ?';
    this.openMessage(false);
  }

  openMessage(resetOffer = true): void {
    if (resetOffer && this.offerMode()) {
      this.offerMode.set(false);
      this.msgOffer = null;
      this.msgBody = 'Bonjour, cette pièce est toujours disponible ?';
    }
    const u = this.auth.user();
    if (u && !this.msgName) {
      this.msgName = u.displayName || u.fullName || '';
    }
    if (u && !this.msgPhone) {
      this.msgPhone = u.whatsapp || u.phone || '';
    }
    this.messageOpen.set(true);
    setTimeout(() => document.getElementById('message-form')?.scrollIntoView({ behavior: 'smooth', block: 'center' }), 50);
  }

  sendMessage(l: ListingDetail): void {
    const offer = this.offerMode() && this.msgOffer !== null && this.msgOffer !== undefined ? Number(this.msgOffer) : null;
    if (this.offerMode() && (offer === null || !isFinite(offer) || offer <= 0)) {
      this.messageError.set('Indique le prix que tu proposes.');
      return;
    }
    if (!this.msgName.trim() || !this.msgPhone.trim() || !this.msgBody.trim()) {
      this.messageError.set('Remplis ton nom, ton téléphone et ton message.');
      return;
    }
    this.messageBusy.set(true);
    this.messageError.set(null);
    if (this.chatMode()) {
      this.startChat(l);
      return;
    }
    this.api.sendMessage(l.id, { name: this.msgName.trim(), phone: this.msgPhone.trim(), body: this.msgBody.trim(), offer }).subscribe({
      next: () => {
        this.messageBusy.set(false);
        this.messageSent.set(true);
      },
      error: (e) => {
        this.messageBusy.set(false);
        this.messageError.set(errorMessage(e));
      },
    });
  }

  private startChat(l: ListingDetail): void {
    const name = this.msgName.trim();
    const phone = this.msgPhone.trim();
    let source: string | null = null;
    try {
      source = sessionStorage.getItem('ferraille.src');
    } catch {
      source = null;
    }
    this.chats.start(l.id, { name, phone, body: this.msgBody.trim(), source }).subscribe({
      next: (r) => {
        this.messageBusy.set(false);
        this.chats.rememberBuyer({ name, phone });
        this.chats.remember({ id: r.id, k: r.token, listingId: l.id, title: l.title, at: Date.now() });
        this.pixel.contact('discussion', l);
        this.followUps.remember({ listingId: l.id, title: l.title, seller: l.seller.displayName, channel: 'discussion' });
        void this.router.navigate(['/discussion', r.id], { queryParams: { k: r.token } });
      },
      error: (e) => {
        this.messageBusy.set(false);
        this.messageError.set(errorMessage(e));
      },
    });
  }

  track(l: ListingDetail, channel: 'whatsapp' | 'appel' | 'messenger'): void {
    this.api.recordContact(l.id, channel).subscribe({ error: () => undefined });
    this.pixel.contact(channel, l);
    this.followUps.remember({ listingId: l.id, title: l.title, seller: l.seller.displayName, channel });
    setTimeout(() => this.relay.set(true), 1200);
    if (this.auth.isLoggedIn()) {
      setTimeout(() => this.contacted.set(true), 1500);
    }
  }

  readonly contacted = signal(false);
  readonly isAdmin = computed(() => this.auth.user()?.role === 'ADMIN');
  readonly converting = signal(false);
  readonly converted = signal(false);
  readonly convertError = signal<string | null>(null);

  looksWanted(l: ListingDetail): boolean {
    return looksWanted(`${l.title} ${l.description ?? ''}`);
  }

  convertToRequest(l: ListingDetail): void {
    if (this.converting()) {
      return;
    }
    this.converting.set(true);
    this.convertError.set(null);
    this.api.convertListingToRequest(l.id).subscribe({
      next: (r) => {
        this.converting.set(false);
        if (this.isOwner() && r.followToken) {
          void this.router.navigate(['/ma-demande', r.followToken]);
          return;
        }
        this.converted.set(true);
        this.listing.update((cur) => (cur ? { ...cur, status: 'ARCHIVED' } : cur));
      },
      error: (e) => {
        this.converting.set(false);
        this.convertError.set(errorMessage(e));
      },
    });
  }

  sellerSlug(l: ListingDetail): string {
    return slugify(l.seller.displayName);
  }

  toggleFeatured(l: ListingDetail): void {
    this.api.adminToggleFeatured(l.id).subscribe({
      next: (r) => this.listing.set({ ...l, featured: r.featured }),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  adminArchive(l: ListingDetail): void {
    this.api.adminArchive(l.id).subscribe({
      next: () => this.listing.set({ ...l, status: 'ARCHIVED', featured: false }),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }
}
