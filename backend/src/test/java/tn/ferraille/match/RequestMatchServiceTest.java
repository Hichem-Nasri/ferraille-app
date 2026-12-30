package tn.ferraille.match;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RequestMatchServiceTest {

    @Test
    void gardeSeulementLePrenomDeLAcheteur() {
        // Étant donné un nom complet avec des espaces en trop
        String fullName = "  Mohamed   Ben Salah ";

        // Quand on calcule le nom affiché au vendeur
        String shown = RequestMatchService.firstName(fullName);

        // Alors seul le prénom reste
        assertThat(shown).isEqualTo("Mohamed");
    }

    @Test
    void afficheAcheteurQuandLeNomManque() {
        // Étant donné un acheteur sans nom
        String fullName = " ";

        // Quand on calcule le nom affiché au vendeur
        String shown = RequestMatchService.firstName(fullName);

        // Alors on affiche un libellé neutre
        assertThat(shown).isEqualTo("Acheteur");
    }
}
