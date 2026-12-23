package tn.ferraille.dispatch;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class WhatsAppTextsTest {

    @Test
    void leVendeurQuiALaPieceRecoitLeWhatsAppDuClient() {
        // Étant donné un client joignable sur WhatsApp
        String lien = "https://ferraille-tn.com/r/abc";

        // Quand le vendeur répond qu'il a la pièce
        String texte = WhatsAppTexts.thanksYes("Nizar Ben Salah", "21622111222", lien);

        // Alors il reçoit le lien direct vers le client et la signature de l'équipe
        assertThat(texte).contains("Nizar").doesNotContain("Ben Salah")
                .contains("https://wa.me/21622111222").contains(lien).endsWith("فريق Ferraille");
    }

    @Test
    void sansNumeroDuClientOnRassureLeVendeur() {
        // Étant donné un client sans numéro
        String lien = "https://ferraille-tn.com/r/abc";

        // Quand le vendeur répond qu'il a la pièce
        String texte = WhatsAppTexts.thanksYes(null, null, lien);

        // Alors aucun lien WhatsApp n'est proposé
        assertThat(texte).doesNotContain("wa.me").contains(lien);
    }

    @Test
    void lesAutresReponsesSontSignees() {
        // Étant donné les réponses « non » et « demande fermée »
        // Quand on les prépare
        // Alors elles sont signées par l'équipe
        assertThat(WhatsAppTexts.thanksNo()).endsWith("فريق Ferraille");
        assertThat(WhatsAppTexts.closed()).endsWith("فريق Ferraille");
    }

    @Test
    void lAcheteurVenuParWhatsAppEstRenvoyeVersSaPageFerraille() {
        // Étant donné un vendeur qui a la pièce à 80 dinars
        java.math.BigDecimal prix = new java.math.BigDecimal("80.000");

        // Quand on prépare le message pour l'acheteur
        String texte = WhatsAppTexts.buyerMatch("Casse Akrem", "Clio 3 · phare", prix,
                "https://ferraille-tn.com/ma-demande/AbCdEfGhIjKlMnOpQrStUvWx");

        // Alors il contient le prix et le lien vers sa page de demande, pas le numéro du vendeur
        assertThat(texte).contains("Casse Akrem").contains("80 DT")
                .contains("https://ferraille-tn.com/ma-demande/").doesNotContain("wa.me")
                .endsWith("فريق Ferraille");
    }

    @Test
    void lAcheteurQuiRepondRecoitLesVendeursEtLeurWhatsApp() {
        // Étant donné deux vendeurs qui ont la pièce, l'un sans ville ni prix
        java.util.List<WhatsAppTexts.Seller> vendeurs = java.util.List.of(
                new WhatsAppTexts.Seller("Hammami Najla", "Krib", new java.math.BigDecimal("120.000"), "21622111222"),
                new WhatsAppTexts.Seller("Casse Ali", null, null, "21633444555"));

        // Quand on prépare la réponse à l'acheteur
        String texte = WhatsAppTexts.sellersFound("Kia Cerato · phare avant", vendeurs);

        // Alors chaque vendeur apparaît avec sa ville, son prix et son lien WhatsApp
        assertThat(texte).contains("Kia Cerato · phare avant").contains("Hammami Najla في Krib · 120 DT")
                .contains("https://wa.me/21622111222").contains("Casse Ali\nhttps://wa.me/21633444555")
                .endsWith("فريق Ferraille");
    }
}
