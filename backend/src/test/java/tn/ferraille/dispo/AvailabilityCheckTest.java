package tn.ferraille.dispo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AvailabilityCheckTest {

    @Test
    void lePrenomEstLePremierMotDuNom() {
        // Étant donné des noms de vendeurs
        // Quand on prépare le prénom du message
        // Alors on garde le premier mot, ou un mot d'accueil si le nom manque
        assertThat(AvailabilityCheck.firstName("Salem Hbaili")).isEqualTo("Salem");
        assertThat(AvailabilityCheck.firstName("  Najem auto ")).isEqualTo("Najem");
        assertThat(AvailabilityCheck.firstName(null)).isEqualTo("صاحبي");
    }

    @Test
    void leJetonEstLongEtUnique() {
        // Étant donné deux jetons générés
        String a = AvailabilityCheck.token();
        String b = AvailabilityCheck.token();

        // Quand on les compare
        // Alors ils font 24 caractères et diffèrent
        assertThat(a).hasSize(24).isNotEqualTo(b);
    }
}
