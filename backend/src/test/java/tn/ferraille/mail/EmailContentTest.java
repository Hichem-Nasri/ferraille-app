package tn.ferraille.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EmailContentTest {

    @Test
    void emailContientLeLienEtLaDesinscription() {
        // Étant donné une demande de client pour un vendeur
        String lien = "https://ferraille-tn.com/r/abc?src=email";
        String stop = "https://ferraille-tn.com/api/email/desabonnement?u=5&s=xyz";

        // Quand on construit l'email
        EmailContent.Email email = EmailContent.build("Mouheb", "🔧 Un client cherche une pièce",
                "Peugeot 206 · compteur — Tu l'as ?", lien, stop);

        // Alors l'objet, le bouton et le lien de désinscription sont présents
        assertThat(email.subject()).isEqualTo("🔧 Un client cherche une pièce");
        assertThat(email.html()).contains("Bonjour Mouheb,").contains("href=\"" + lien + "\"").contains("Ne plus recevoir");
        assertThat(email.text()).contains(lien).contains(stop);
    }

    @Test
    void texteDuClientEstEchappe() {
        // Étant donné un message de client contenant du HTML
        String message = "<script>alert(1)</script> phare & feu";

        // Quand on construit l'email
        EmailContent.Email email = EmailContent.build("", "Nouveau message", message, "https://x.tn/", "https://x.tn/stop");

        // Alors le HTML est neutralisé et la salutation reste polie
        assertThat(email.html()).doesNotContain("<script>").contains("&lt;script&gt;").contains("phare &amp; feu");
        assertThat(email.html()).contains("Bonjour,");
    }

    @Test
    void recapitulatifListeChaqueDemandeAvecSonLien() {
        // Étant donné deux demandes de clients pour un vendeur
        java.util.List<EmailContent.DigestItem> demandes = java.util.List.of(
                new EmailContent.DigestItem("Peugeot 206 · compteur", "https://ferraille-tn.com/r/aaa?src=email"),
                new EmailContent.DigestItem("Peugeot 5008 · case", "https://ferraille-tn.com/r/bbb?src=email"));

        // Quand on construit le récapitulatif
        EmailContent.Email email = EmailContent.digest("Mouheb", demandes, "https://ferraille-tn.com/stop");

        // Alors l'objet compte les clients et chaque demande a son bouton
        assertThat(email.subject()).isEqualTo("🔧 2 clients cherchent des pièces que tu as peut-être");
        assertThat(email.html()).contains("Peugeot 206 · compteur").contains("/r/aaa?src=email")
                .contains("/r/bbb?src=email").contains("Je l'ai").contains("Ne plus recevoir");
        assertThat(email.text()).contains("Peugeot 5008 · case → https://ferraille-tn.com/r/bbb?src=email");
    }

    @Test
    void recapitulatifAuSingulierPourUneSeuleDemande() {
        // Étant donné une seule demande
        java.util.List<EmailContent.DigestItem> demandes = java.util.List.of(
                new EmailContent.DigestItem("Kia Picanto · phare", "https://ferraille-tn.com/r/ccc"));

        // Quand on construit le récapitulatif
        EmailContent.Email email = EmailContent.digest("", demandes, "https://ferraille-tn.com/stop");

        // Alors le texte est au singulier
        assertThat(email.subject()).isEqualTo("🔧 Un client cherche une pièce que tu as peut-être");
        assertThat(email.html()).contains("Ce client cherche une pièce").contains("n&#39;a pas encore");
    }
}
