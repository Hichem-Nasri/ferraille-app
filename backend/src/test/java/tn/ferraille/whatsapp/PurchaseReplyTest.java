package tn.ferraille.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PurchaseReplyTest {

    private static final String TOKEN = "kFeRaYyq0teP5_0IKoDAeLXK";

    @Test
    void chaqueBoutonDuSuiviSeRelitAvecSaReponse() {
        // Étant donné les trois boutons du message de suivi d'une demande
        // Quand WhatsApp renvoie leur charge utile
        // Alors on retrouve la réponse de l'acheteur et le jeton de sa demande
        for (PurchaseReply.Outcome outcome : PurchaseReply.Outcome.values()) {
            assertThat(PurchaseReply.parse(PurchaseReply.payload(outcome, TOKEN)))
                    .contains(new PurchaseReply(outcome, TOKEN));
        }
    }

    @Test
    void lesBoutonsDesVendeursNeSontPasDesReponsesDAchat() {
        // Étant donné la charge utile d'un bouton « j'ai la pièce » d'un vendeur
        // Quand on la lit comme une réponse de suivi d'achat
        // Alors elle est ignorée
        assertThat(PurchaseReply.parse(ButtonReply.yes(TOKEN))).isEmpty();
    }

    @Test
    void uneChargeUtileMalFormeeEstIgnoree() {
        // Étant donné des charges utiles inconnues ou trafiquées
        // Quand on les lit
        // Alors aucune réponse n'est retenue
        assertThat(PurchaseReply.parse(null)).isEmpty();
        assertThat(PurchaseReply.parse("achat:peutetre:" + TOKEN)).isEmpty();
        assertThat(PurchaseReply.parse("achat:ferraille:court")).isEmpty();
        assertThat(PurchaseReply.parse("achat:ferraille:" + TOKEN + "' or 1=1")).isEmpty();
    }
}
