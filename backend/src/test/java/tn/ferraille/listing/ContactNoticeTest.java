package tn.ferraille.listing;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ContactNoticeTest {

    @Test
    void premierContactPrevientLeVendeur() {
        // Étant donné une annonce dont le vendeur n'a jamais été prévenu
        Instant dernierAvis = null;

        // Quand un acheteur clique sur Contacter
        boolean prevenir = ListingService.shouldNotifyContact(dernierAvis, Instant.now());

        // Alors le vendeur est prévenu
        assertThat(prevenir).isTrue();
    }

    @Test
    void contactsRapprochesNeSpamentPasLeVendeur() {
        // Étant donné un vendeur prévenu il y a une heure
        Instant maintenant = Instant.now();
        Instant dernierAvis = maintenant.minus(Duration.ofHours(1));

        // Quand un autre acheteur clique sur Contacter
        boolean prevenir = ListingService.shouldNotifyContact(dernierAvis, maintenant);

        // Alors on ne le prévient pas une deuxième fois
        assertThat(prevenir).isFalse();
    }

    @Test
    void nouveauContactApresSixHeuresPrevientDeNouveau() {
        // Étant donné un vendeur prévenu il y a sept heures
        Instant maintenant = Instant.now();
        Instant dernierAvis = maintenant.minus(Duration.ofHours(7));

        // Quand un nouvel acheteur clique sur Contacter
        boolean prevenir = ListingService.shouldNotifyContact(dernierAvis, maintenant);

        // Alors le vendeur est prévenu de nouveau
        assertThat(prevenir).isTrue();
    }
}
