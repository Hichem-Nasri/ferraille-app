package tn.ferraille.dispatch;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DispatchDoubtTest {

    @Test
    void unPremierJeLaiEstMontreALAcheteur() {
        // Étant donné un vendeur qui n'a répondu « je l'ai » à aucune autre demande récemment
        int recents = 0;
        int doutes = 0;

        // Quand il répond « je l'ai »
        boolean enDoute = DispatchService.doubtful(recents, doutes);

        // Alors sa réponse est montrée normalement
        assertThat(enDoute).isFalse();
    }

    @Test
    void desJeLaiEnRafaleSontMisDeCote() {
        // Étant donné un vendeur qui a déjà répondu « je l'ai » à trois demandes dans les deux dernières heures
        int recents = 3;
        int doutes = 0;

        // Quand il répond encore « je l'ai »
        boolean enDoute = DispatchService.doubtful(recents, doutes);

        // Alors la réponse attend une vérification
        assertThat(enDoute).isTrue();
    }

    @Test
    void unVendeurDejaSignaleResteEnDoute() {
        // Étant donné un vendeur dont une réponse a déjà été signalée injoignable
        int recents = 0;
        int doutes = 1;

        // Quand il répond « je l'ai »
        boolean enDoute = DispatchService.doubtful(recents, doutes);

        // Alors sa réponse attend une vérification
        assertThat(enDoute).isTrue();
    }
}
