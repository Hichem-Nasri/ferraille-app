package tn.ferraille.boost;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tn.ferraille.mail.EmailContent;

class BoostThanksEmailTest {

    @Test
    void leRemerciementAnnonceLaDureeEtMeneAuxAnnonces() {
        // Étant donné un vendeur boosté pour 14 jours
        // Quand on prépare son email de remerciement
        // Alors il annonce la durée, le badge et mène à ses annonces
        EmailContent.Email email = EmailContent.boostThanks("Najem", 14, "https://ferraille-tn.com/c/abc?r=/mes-annonces",
                "https://ferraille-tn.com/api/email/desabonnement?u=1&s=x");
        assertThat(email.text()).contains("14 يوم").contains("مميّز").contains("/mes-annonces").contains("فريق Ferraille");
        assertThat(email.html()).contains("عسلامة Najem").contains("desabonnement");
    }
}
