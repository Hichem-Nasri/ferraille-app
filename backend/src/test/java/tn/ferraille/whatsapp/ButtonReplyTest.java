package tn.ferraille.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ButtonReplyTest {

    private static final String TOKEN = "AbCdEfGhIjKlMnOpQrStUv_-";

    @Test
    void lesBoutonsOuiEtNonSontRelusAvecLeurJeton() {
        // Étant donné les charges utiles des deux boutons d'une demande
        String oui = ButtonReply.yes(TOKEN);
        String non = ButtonReply.no(TOKEN);

        // Quand le webhook les renvoie
        ButtonReply a = ButtonReply.parse(oui).orElseThrow();
        ButtonReply b = ButtonReply.parse(non).orElseThrow();

        // Alors on retrouve la réponse et l'envoi concerné
        assertThat(a).isEqualTo(new ButtonReply(true, TOKEN));
        assertThat(b).isEqualTo(new ButtonReply(false, TOKEN));
    }

    @Test
    void uneChargeUtileInconnueEstIgnoree() {
        // Étant donné des boutons qui ne viennent pas d'une demande
        List<String> autres = java.util.Arrays.asList(null, "", "oui", "oui:court", "peut-être:" + TOKEN, "oui:" + TOKEN + "'; drop");

        // Quand on les lit
        long reconnus = autres.stream().filter(p -> ButtonReply.parse(p).isPresent()).count();

        // Alors aucun n'est pris pour une réponse
        assertThat(reconnus).isZero();
    }

    @Test
    void lesReponsesRapidesPrecedentLeBoutonLien() {
        // Étant donné un message avec deux réponses rapides et un lien
        List<String> rapides = List.of(ButtonReply.yes(TOKEN), ButtonReply.no(TOKEN));

        // Quand on construit les composants du modèle
        List<Map<String, Object>> components = WhatsAppClient.components(List.of("Akrem", "Clio 3 : phare", "Sfax"), rapides, TOKEN);

        // Alors les boutons sont numérotés dans l'ordre du modèle
        assertThat(components).hasSize(4);
        assertThat(components.get(1)).containsEntry("sub_type", "quick_reply").containsEntry("index", "0");
        assertThat(components.get(2)).containsEntry("sub_type", "quick_reply").containsEntry("index", "1");
        assertThat(components.get(3)).containsEntry("sub_type", "url").containsEntry("index", "2");
    }
}
