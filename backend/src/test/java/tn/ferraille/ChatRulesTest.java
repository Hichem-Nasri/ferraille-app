package tn.ferraille;

import org.junit.jupiter.api.Test;
import tn.ferraille.chat.ChatRules;

import static org.assertj.core.api.Assertions.assertThat;

class ChatRulesTest {

    @Test
    void numeroLocalRecoitLIndicatifTunisien() {
        // Étant donné un numéro tunisien saisi avec des espaces
        String saisi = "98 271 105";

        // Quand on le normalise
        String numero = ChatRules.phone(saisi);

        // Alors il est préfixé par 216
        assertThat(numero).isEqualTo("21698271105");
    }

    @Test
    void numeroInternationalEstConserve() {
        // Étant donné un numéro saisi avec le préfixe 00
        String saisi = "0033 6 12 34 56 78";

        // Quand on le normalise
        String numero = ChatRules.phone(saisi);

        // Alors le préfixe 00 est retiré et le reste conservé
        assertThat(numero).isEqualTo("33612345678");
    }

    @Test
    void numeroTropCourtEstRefuse() {
        // Étant donné un numéro incomplet
        String saisi = "1234";

        // Quand on le normalise
        String numero = ChatRules.phone(saisi);

        // Alors il est refusé
        assertThat(numero).isNull();
    }

    @Test
    void messageVideEstRefuse() {
        // Étant donné un message composé d'espaces
        String saisi = "   \n  ";

        // Quand on le nettoie
        String texte = ChatRules.body(saisi);

        // Alors il est refusé
        assertThat(texte).isNull();
    }

    @Test
    void messageTropLongEstTronque() {
        // Étant donné un message de 1500 caractères
        String saisi = "a".repeat(1500);

        // Quand on le nettoie
        String texte = ChatRules.body(saisi);

        // Alors il est limité à 1000 caractères
        assertThat(texte).hasSize(1000);
    }

    @Test
    void deuxJetonsSontDifferents() {
        // Étant donné deux jetons générés
        String premier = ChatRules.token();
        String second = ChatRules.token();

        // Quand on les compare
        boolean identiques = premier.equals(second);

        // Alors ils sont différents et de 32 caractères
        assertThat(identiques).isFalse();
        assertThat(premier).hasSize(32);
    }
}
