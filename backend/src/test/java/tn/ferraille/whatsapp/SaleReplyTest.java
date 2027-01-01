package tn.ferraille.whatsapp;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SaleReplyTest {

    @Test
    void litLesDeuxBoutonsDeConfirmation() {
        // Étant donné les charges utiles des deux boutons
        String token = "a1b2c3d4e5f6a7b8c9d0e1f2";

        // Quand on les relit
        SaleReply oui = SaleReply.parse(SaleReply.yes(token)).orElseThrow();
        SaleReply non = SaleReply.parse(SaleReply.no(token)).orElseThrow();

        // Alors on retrouve la réponse et le jeton
        assertThat(oui.sold()).isTrue();
        assertThat(non.sold()).isFalse();
        assertThat(oui.token()).isEqualTo(token);
    }

    @Test
    void ignoreLesAutresBoutons() {
        // Étant donné des charges utiles d'autres messages ou mal formées
        String demande = "oui:abcdefghijklmnop";
        String achat = "achat:ferraille:abcdefghijklmnop";
        String pirate = "vente:oui:<script>";

        // Quand on les lit comme une confirmation de vente
        // Alors aucune n'est acceptée
        assertThat(SaleReply.parse(demande)).isEmpty();
        assertThat(SaleReply.parse(achat)).isEmpty();
        assertThat(SaleReply.parse(pirate)).isEmpty();
        assertThat(SaleReply.parse(null)).isEmpty();
    }
}
