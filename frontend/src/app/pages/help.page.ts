import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FACEBOOK_PAGE } from '../shared/site-footer.component';

const CONTACT_EMAIL = 'nasri.hichem.pro@gmail.com';

interface Faq {
  q: string;
  a: string;
}

@Component({
  selector: 'fr-help-page',
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <article class="page legal">
      <h1>Centre d'aide</h1>
      <p class="muted">Les réponses aux questions les plus fréquentes sur Ferraille.</p>

      <h2>🔎 Tu cherches une pièce</h2>
      @for (f of buyers; track f.q) {
        <details><summary>{{ f.q }}</summary><p>{{ f.a }}</p></details>
      }
      <a class="btn btn-primary" routerLink="/demandes">Demander une pièce</a>

      <h2>💰 Tu vends des pièces</h2>
      @for (f of sellers; track f.q) {
        <details><summary>{{ f.q }}</summary><p>{{ f.a }}</p></details>
      }
      <a class="btn btn-lime" routerLink="/vendre">Publier une pièce</a>

      <h2>🛡️ Sécurité</h2>
      @for (f of safety; track f.q) {
        <details><summary>{{ f.q }}</summary><p>{{ f.a }}</p></details>
      }

      <h2 id="contact">✉️ Nous contacter</h2>
      <p>Une question, un problème avec une annonce ou un vendeur ? Écris-nous, on répond en général dans la journée.</p>
      <div class="row contact">
        <a class="btn btn-ghost" [href]="'mailto:' + email">✉️ {{ email }}</a>
        <a class="btn btn-ghost" [href]="facebook" target="_blank" rel="noopener">💬 Page Facebook</a>
      </div>
    </article>
  `,
  styles: `
    .legal { line-height: 1.6; font-size: 15px; }
    h1 { font-size: 28px; }
    h2 { font-size: 19px; margin-top: 10px; }
    p { margin: 0; color: var(--ink-2); }
    details { background: var(--white); border: 1px solid var(--line); border-radius: 14px; padding: 12px 14px; }
    summary { font-weight: 700; cursor: pointer; }
    details p { margin-top: 8px; }
    .contact { gap: 8px; flex-wrap: wrap; }
  `,
})
export class HelpPage {
  readonly email = CONTACT_EMAIL;
  readonly facebook = FACEBOOK_PAGE;

  readonly buyers: Faq[] = [
    { q: 'Comment acheter une pièce ?', a: 'Cherche ta pièce par nom, par voiture ou par numéro de châssis, puis contacte directement le vendeur sur WhatsApp ou par téléphone. Ferraille ne prend aucune commission : le prix et la livraison se discutent avec le vendeur.' },
    { q: 'Je ne trouve pas ma pièce, que faire ?', a: 'Fais une demande gratuite, sans compte. Elle est envoyée aux casses qui ont des pièces pour ta marque. Ceux qui l\'ont te répondent, et ta page « Ma demande » se met à jour. On te prévient aussi dès qu\'une pièce correspondante est publiée.' },
    { q: 'Comment chercher avec le numéro de châssis ?', a: 'Tape les 17 caractères du numéro de châssis (case E de la carte grise) dans la barre de recherche ou dans « Mon garage ». Le site reconnaît la marque et l\'année, et parfois le modèle, et affiche les pièces pour ta voiture.' },
    { q: 'Est-ce que Ferraille livre les pièces ?', a: 'Non. Ferraille met en relation l\'acheteur et le vendeur. Certains vendeurs proposent la livraison : c\'est indiqué sur l\'annonce, et tu t\'arranges directement avec eux.' },
  ];

  readonly sellers: Faq[] = [
    { q: 'Combien ça coûte de vendre sur Ferraille ?', a: 'Rien. La publication est gratuite et sans commission : les acheteurs te contactent directement et tu gardes tout le prix de la vente.' },
    { q: 'Comment publier une pièce ?', a: 'Clique sur « Vendre », ajoute une photo, écris ce que c\'est (par exemple « phare avant droit Golf 7 ») et ton prix. En une minute, ta pièce est en ligne. Les casses peuvent publier plusieurs pièces d\'un coup.' },
    { q: 'Comment recevoir plus de clients ?', a: 'Mets un titre précis (pièce + marque + modèle), un prix et de bonnes photos. Partage ensuite ta pièce sur ton statut WhatsApp et dans les groupes Facebook avec le bouton « Partager ». Réponds vite aux demandes : ton badge « Répond vite » rassure les acheteurs.' },
    { q: 'Je ne veux plus recevoir de demandes', a: 'Écris « stop » au numéro WhatsApp de Ferraille, ou contacte-nous : tu ne recevras plus de demandes. Écris « start » pour les recevoir de nouveau.' },
  ];

  readonly safety: Faq[] = [
    { q: 'Comment acheter en toute sécurité ?', a: 'Vérifie la pièce avant de payer, de préférence sur place. Méfie-toi d\'un prix trop bas ou d\'une demande de paiement à l\'avance. Les badges « Casse vérifiée », « Répond vite » et les ventes via Ferraille t\'aident à choisir.' },
    { q: 'Signaler une annonce ou un vendeur', a: 'Si une annonce est fausse, trompeuse ou si un vendeur pose problème, écris-nous avec le lien de l\'annonce : nous vérifions et la retirons si besoin.' },
  ];
}
