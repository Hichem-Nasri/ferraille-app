import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';

const CONTACT_EMAIL = 'contact@ferraille-tn.com';

@Component({
  selector: 'fr-privacy-page',
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <article class="page legal">
      <h1>Politique de confidentialité</h1>
      <p class="muted">Dernière mise à jour : 22 novembre 2026</p>

      <h2>Qui sommes-nous ?</h2>
      <p>Ferraille (ferraille-tn.com) est une plateforme gratuite de petites annonces de pièces auto d'occasion en Tunisie. Elle met en relation des vendeurs (particuliers et casses) et des acheteurs, qui se contactent directement.</p>

      <h2>Données collectées</h2>
      <ul>
        <li><strong>Connexion avec Facebook :</strong> ton identifiant Facebook propre à Ferraille, ton nom, ta photo de profil et ton adresse e-mail si tu l'autorises. Nous ne publions jamais rien sur ton compte et n'accédons ni à tes amis ni à tes messages.</li>
        <li><strong>Profil :</strong> ville, numéro WhatsApp, téléphone, lien Facebook ou Messenger, nom de la casse. Ces informations sont affichées sur tes annonces pour que les acheteurs puissent te contacter.</li>
        <li><strong>Annonces :</strong> photos, description, prix, véhicules compatibles.</li>
        <li><strong>Messages :</strong> quand un acheteur écrit au vendeur depuis une annonce, son nom, son téléphone et son message sont transmis au vendeur. L'équipe Ferraille peut les consulter pour transmettre le message aux vendeurs qu'elle accompagne et lutter contre les abus.</li>
        <li><strong>Statistiques :</strong> nombre de vues et de clics sur les boutons de contact de chaque annonce, avec leur date.</li>
      </ul>

      <h2>Utilisation</h2>
      <p>Ces données servent uniquement à faire fonctionner le service : afficher tes annonces, te permettre de te connecter et permettre aux acheteurs de te joindre. Elles ne sont ni vendues ni partagées à des fins publicitaires.</p>

      <h2 id="cookies">Cookies et mesure d'audience</h2>
      <p>Ferraille enregistre sur ton appareil quelques informations utiles au service : ta langue, ta voiture dans « Mon garage », tes favoris et le suivi de tes demandes. Le site compte les pages vues de façon anonyme pour améliorer le service, et utilise Google Analytics pour mesurer l'audience et le pixel Meta (Facebook) pour mesurer l'efficacité de ses publicités. Tu peux effacer ces données à tout moment depuis les réglages de ton navigateur.</p>

      <h2>Conservation et suppression</h2>
      <p>Tes données sont conservées tant que ton compte existe. Tu peux supprimer ton compte et toutes tes annonces à tout moment depuis ton profil. Voir aussi <a routerLink="/suppression-donnees">la page de suppression des données</a>.</p>

      <h2>Contact</h2>
      <p>Pour toute question : <a [href]="'mailto:' + email">{{ email }}</a></p>
    </article>
  `,
  styles: `
    .legal { line-height: 1.6; font-size: 15px; }
    h1 { font-size: 28px; }
    h2 { font-size: 18px; margin-top: 8px; }
    p, ul { margin: 0; color: var(--ink-2); }
    li { margin-bottom: 6px; }
  `,
})
export class PrivacyPage {
  readonly email = CONTACT_EMAIL;
}

@Component({
  selector: 'fr-data-deletion-page',
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <article class="page legal">
      <h1>Supprimer tes données</h1>
      <p>Tu peux supprimer ton compte Ferraille et toutes les données associées à tout moment :</p>
      <ol>
        <li>Connecte-toi sur <a routerLink="/connexion">ferraille-tn.com</a> (avec Facebook ou ton e-mail).</li>
        <li>Ouvre <a routerLink="/profil">ton profil</a>.</li>
        <li>Clique sur « Supprimer mon compte et mes annonces » et confirme.</li>
      </ol>
      <p>Ton nom, ta photo, ton e-mail, tes numéros, ton lien Facebook et ton identifiant Facebook sont effacés immédiatement, et toutes tes annonces sont retirées du site.</p>
      <p>Tu peux aussi retirer l'accès de Ferraille depuis Facebook : Paramètres › Applications et sites web › Ferraille › Supprimer.</p>
      <p>Si tu ne peux plus te connecter, écris-nous à <a [href]="'mailto:' + email">{{ email }}</a> : la suppression est faite sous 7 jours.</p>
    </article>
  `,
  styles: `
    .legal { line-height: 1.6; font-size: 15px; }
    h1 { font-size: 28px; }
    p, ol { margin: 0; color: var(--ink-2); }
    li { margin-bottom: 6px; }
  `,
})
export class DataDeletionPage {
  readonly email = CONTACT_EMAIL;
}

@Component({
  selector: 'fr-terms-page',
  standalone: true,
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <article class="page legal">
      <h1>Conditions d'utilisation</h1>
      <p class="muted">Dernière mise à jour : 21 décembre 2026</p>

      <h2>1. Le service</h2>
      <p>Ferraille (ferraille-tn.com) est une plateforme de petites annonces de pièces auto d'occasion en Tunisie. Elle permet aux vendeurs (particuliers, casses et professionnels) de publier des pièces, et aux acheteurs de les trouver ou de les demander. Ferraille met les personnes en relation : elle n'achète, ne vend, ne stocke et ne livre aucune pièce.</p>

      <h2>2. Gratuité</h2>
      <p>La publication d'annonces, la recherche et les demandes de pièces sont gratuites. Ferraille ne prend aucune commission sur les ventes. Des services payants facultatifs pourront être proposés plus tard ; ils seront clairement indiqués avant tout paiement.</p>

      <h2>3. Les annonces</h2>
      <ul>
        <li>Le vendeur publie uniquement des pièces qu'il possède réellement et qu'il a le droit de vendre.</li>
        <li>Le titre, les photos, le prix et l'état décrits doivent être exacts. Les photos doivent montrer la vraie pièce.</li>
        <li>Sont interdits : les pièces volées, les contrefaçons présentées comme d'origine, les annonces trompeuses, les doublons et tout contenu sans rapport avec la pièce auto.</li>
        <li>Ferraille peut corriger un titre ou une catégorie pour les rendre plus clairs, et retirer toute annonce qui ne respecte pas ces règles.</li>
      </ul>

      <h2>4. Les ventes</h2>
      <p>La vente se conclut directement entre l'acheteur et le vendeur, qui s'accordent sur le prix, le paiement, la livraison et l'éventuelle garantie. Ferraille n'est pas partie à la vente et ne peut pas garantir la qualité, la conformité ou la disponibilité des pièces. L'acheteur est invité à vérifier la pièce avant de payer.</p>

      <h2>5. Les demandes de pièces</h2>
      <p>Une demande est transmise aux vendeurs susceptibles d'avoir la pièce, par la messagerie du site, par e-mail et, pour certains vendeurs, par WhatsApp. Un vendeur peut à tout moment arrêter de recevoir des demandes en écrivant « stop » au numéro WhatsApp de Ferraille ou en nous contactant.</p>

      <h2>6. Comptes</h2>
      <p>Chaque utilisateur est responsable des informations de son compte et de ses annonces. Ferraille peut suspendre un compte en cas d'abus, de fraude ou de non-respect de ces conditions. Tu peux supprimer ton compte à tout moment depuis ton profil.</p>

      <h2>7. Données personnelles</h2>
      <p>Le traitement de tes données est décrit dans la <a routerLink="/confidentialite">politique de confidentialité</a>.</p>

      <h2>8. Contact</h2>
      <p>Pour toute question ou pour signaler une annonce : <a [href]="'mailto:' + email">{{ email }}</a>.</p>
    </article>
  `,
  styles: `
    .legal { line-height: 1.6; font-size: 15px; }
    h1 { font-size: 28px; }
    h2 { font-size: 18px; margin-top: 8px; }
    p, ul { margin: 0; color: var(--ink-2); }
    li { margin-bottom: 6px; }
  `,
})
export class TermsPage {
  readonly email = CONTACT_EMAIL;
}
