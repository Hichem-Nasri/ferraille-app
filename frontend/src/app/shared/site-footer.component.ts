import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink } from '@angular/router';
import { filter, map } from 'rxjs';
import { I18nService, TranslatePipe } from '../core/i18n';

export const FACEBOOK_PAGE = 'https://www.facebook.com/1384960364711928';

const HIDDEN = ['/admin', '/discussion', '/publier', '/r/', '/n/'];

@Component({
  selector: 'fr-site-footer',
  standalone: true,
  imports: [RouterLink, TranslatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (visible()) {
      <footer class="footer">
        <div class="inner">
          <div class="brand">
            <span class="name">Ferraille <span class="ar">فيراي</span></span>
            <span class="tag">{{ 'La plateforme des pièces auto d’occasion et des casses en Tunisie. Contact direct avec le vendeur, sans commission.' | t }}</span>
          </div>
          <nav class="cols" aria-label="Liens du site">
            <div class="col">
              <span class="title">{{ 'Navigation' | t }}</span>
              <a routerLink="/">{{ 'Chercher une pièce' | t }}</a>
              <a routerLink="/demandes">{{ 'Demander une pièce' | t }}</a>
              <a routerLink="/vendre">{{ 'Vendre une pièce' | t }}</a>
              <a routerLink="/casses">{{ 'Les casses' | t }}</a>
            </div>
            <div class="col">
              <span class="title">{{ 'Aide' | t }}</span>
              <a routerLink="/aide">{{ 'Centre d’aide' | t }}</a>
              <a routerLink="/aide" fragment="contact">{{ 'Nous contacter' | t }}</a>
              <a [href]="facebook" target="_blank" rel="noopener">Facebook</a>
            </div>
            <div class="col">
              <span class="title">{{ 'Informations légales' | t }}</span>
              <a routerLink="/conditions">{{ 'Conditions d’utilisation' | t }}</a>
              <a routerLink="/confidentialite">{{ 'Confidentialité' | t }}</a>
              <a routerLink="/confidentialite" fragment="cookies">{{ 'Cookies' | t }}</a>
              <a routerLink="/suppression-donnees">{{ 'Supprimer mes données' | t }}</a>
            </div>
          </nav>
          <div class="bottom">
            <span>© {{ year }} Ferraille · ferraille-tn.com</span>
            <button type="button" class="lang" (click)="i18n.toggle()">{{ i18n.lang() === 'fr' ? 'عربي' : 'Français' }}</button>
          </div>
        </div>
      </footer>
    }
  `,
  styles: `
    .footer { background: var(--forest, #0e3b2e); color: #dfe9e4; padding: 28px 20px calc(110px + env(safe-area-inset-bottom)); margin-top: -80px; }
    .inner { max-width: 1100px; margin: 0 auto; display: flex; flex-direction: column; gap: 22px; }
    .brand { display: flex; flex-direction: column; gap: 6px; }
    .name { font-weight: 900; font-size: 22px; color: #fff; }
    .ar { color: #c6f36b; margin-inline-start: 6px; }
    .tag { font-size: 14px; line-height: 1.5; max-width: 520px; }
    .cols { display: grid; grid-template-columns: repeat(2, 1fr); gap: 18px; }
    .col { display: flex; flex-direction: column; gap: 8px; font-size: 14px; }
    .title { font-weight: 800; color: #c6f36b; font-size: 13px; text-transform: uppercase; letter-spacing: .4px; }
    .col a { color: #dfe9e4; font-weight: 500; }
    .bottom { display: flex; justify-content: space-between; align-items: center; gap: 12px; border-top: 1px solid rgba(255,255,255,.15); padding-top: 14px; font-size: 13px; }
    .lang { background: transparent; border: 1px solid rgba(255,255,255,.3); color: #fff; border-radius: 999px; padding: 6px 14px; font-weight: 700; cursor: pointer; }
    @media (min-width: 900px) {
      .footer { padding-bottom: 32px; margin-top: -100px; }
      .cols { grid-template-columns: repeat(3, 1fr); }
    }
  `,
})
export class SiteFooterComponent {
  readonly i18n = inject(I18nService);
  private readonly router = inject(Router);
  readonly facebook = FACEBOOK_PAGE;
  readonly year = new Date().getFullYear();
  readonly visible = toSignal(
    this.router.events.pipe(
      filter((e): e is NavigationEnd => e instanceof NavigationEnd),
      map((e) => !HIDDEN.some((p) => e.urlAfterRedirects.startsWith(p))),
    ),
    { initialValue: false },
  );
}
