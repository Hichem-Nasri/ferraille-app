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
}
