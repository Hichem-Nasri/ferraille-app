package tn.ferraille.dispatch;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ResponsivenessTest {

    @Test
    void unVendeurQuiRepondSouventObtientLeBadge() {
        // Étant donné un vendeur qui a répondu à 3 demandes sur 10
        long repondues = 3;
        long recues = 10;

        // Quand on évalue sa réactivité
        boolean rapide = Responsiveness.fast(repondues, recues);

        // Alors il reçoit le badge
        assertThat(rapide).isTrue();
    }

    @Test
    void uneSeuleReponseOuUnFaibleTauxNeSuffisentPas() {
        // Étant donné un vendeur avec une seule réponse et un autre qui répond rarement
        // Quand on évalue leur réactivité
        // Alors aucun n'a le badge
        assertThat(Responsiveness.fast(1, 1)).isFalse();
        assertThat(Responsiveness.fast(2, 20)).isFalse();
        assertThat(Responsiveness.fast(0, 0)).isFalse();
    }
}
