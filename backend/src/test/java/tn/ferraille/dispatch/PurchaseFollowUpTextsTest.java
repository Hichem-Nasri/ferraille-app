package tn.ferraille.dispatch;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PurchaseFollowUpTextsTest {

    private static final String FOLLOW = "https://ferraille-tn.com/ma-demande/kFeRaYyq0teP5_0IKoDAeLXK";

    @Test
    void lAcheteurQuiAAcheteRecoitLeLienPourDonnerSonAvis() {
        // Étant donné un acheteur qui répond avoir acheté chez un vendeur Ferraille
        // Quand on prépare la réponse
        // Alors elle contient sa page de demande et la signature
        assertThat(WhatsAppTexts.boughtHere(FOLLOW)).contains(FOLLOW).endsWith("فريق Ferraille");
    }

    @Test
    void lAcheteurQuiChercheEncoreGardeSaPageDeSuivi() {
        // Étant donné un acheteur qui cherche encore sa pièce
        // Quand on prépare la réponse
        // Alors elle lui rappelle que sa demande reste ouverte, avec sa page de suivi
        assertThat(WhatsAppTexts.stillLooking(FOLLOW)).contains("مازال مفتوح").contains(FOLLOW);
    }

    @Test
    void lAcheteurQuiATrouveAilleursPeutFaireUneNouvelleDemande() {
        // Étant donné un acheteur qui a trouvé sa pièce ailleurs
        // Quand on prépare la réponse
        // Alors elle propose le lien pour une nouvelle demande
        assertThat(WhatsAppTexts.foundElsewhere("https://ferraille-tn.com/demandes")).contains("/demandes");
    }
}
