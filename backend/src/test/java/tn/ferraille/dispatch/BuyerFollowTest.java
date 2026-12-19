package tn.ferraille.dispatch;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BuyerFollowTest {

    @Test
    void leJetonDeSuiviEstSurEtUtilisableDansUnLien() {
        // Étant donné deux jetons générés
        String a = BuyerFollow.newToken();
        String b = BuyerFollow.newToken();
        // Quand on les vérifie
        // Alors ils sont valides, de 24 caractères et différents
        assertThat(a).hasSize(24).matches("[A-Za-z0-9_-]+");
        assertThat(BuyerFollow.validToken(a)).isTrue();
        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void unJetonMalFormeEstRefuse() {
        // Étant donné des jetons vides, trop courts ou avec des caractères interdits
        // Quand on les vérifie
        // Alors ils sont refusés avant toute lecture en base
        assertThat(BuyerFollow.validToken(null)).isFalse();
        assertThat(BuyerFollow.validToken("abc")).isFalse();
        assertThat(BuyerFollow.validToken("abcdefghijklmnop'; drop")).isFalse();
    }
}
