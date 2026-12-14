package tn.ferraille.listing;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ListingViewCountTest {

    @Test
    void visiteurAnonymeEstCompte() {
        // Étant donné un visiteur non connecté
        Long visiteur = null;

        // Quand il ouvre l'annonce du vendeur 7
        boolean compte = ListingService.countsAsView(7L, visiteur, null);

        // Alors la vue est comptée
        assertThat(compte).isTrue();
    }

    @Test
    void autreUtilisateurEstCompte() {
        // Étant donné un utilisateur connecté qui n'est pas le vendeur
        Long visiteur = 12L;

        // Quand il ouvre l'annonce du vendeur 7
        boolean compte = ListingService.countsAsView(7L, visiteur, "USER");

        // Alors la vue est comptée
        assertThat(compte).isTrue();
    }

    @Test
    void vendeurNeComptePasSurSaPropreAnnonce() {
        // Étant donné le vendeur connecté
        Long visiteur = 7L;

        // Quand il ouvre sa propre annonce
        boolean compte = ListingService.countsAsView(7L, visiteur, "USER");

        // Alors la vue n'est pas comptée
        assertThat(compte).isFalse();
    }

    @Test
    void adminNeComptePas() {
        // Étant donné un administrateur connecté
        Long visiteur = 1L;

        // Quand il ouvre l'annonce d'un vendeur
        boolean compte = ListingService.countsAsView(7L, visiteur, "ADMIN");

        // Alors la vue n'est pas comptée
        assertThat(compte).isFalse();
    }
}
