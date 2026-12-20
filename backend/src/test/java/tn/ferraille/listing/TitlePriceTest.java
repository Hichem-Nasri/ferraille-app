package tn.ferraille.listing;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class TitlePriceTest {

    @Test
    void retireLePrixAvecLeMotPrixEtLaDevise() {
        // Étant donné un titre qui contient le prix
        String titre = "2 feu avant golf 4 prix 350 dt";

        // Quand on sépare le prix du titre
        TitlePrice.Result r = TitlePrice.split(titre);

        // Alors le titre est propre et le prix est trouvé
        assertThat(r.title()).isEqualTo("2 feu avant golf 4");
        assertThat(r.price()).isEqualByComparingTo(new BigDecimal("350"));
    }

    @Test
    void retireLePrixColleALaDevise() {
        // Étant donné un prix collé à « dt » au milieu du titre
        String titre = "Moteur clio 4 1500dt complet";

        // Quand on sépare le prix du titre
        TitlePrice.Result r = TitlePrice.split(titre);

        // Alors le prix est retiré du titre
        assertThat(r.title()).isEqualTo("Moteur clio 4 complet");
        assertThat(r.price()).isEqualByComparingTo(new BigDecimal("1500"));
    }

    @Test
    void comprendLesMilliers() {
        // Étant donné un prix avec un séparateur de milliers
        String titre = "Boite de vitesse 407 - 1.200 DT";

        // Quand on sépare le prix du titre
        TitlePrice.Result r = TitlePrice.split(titre);

        // Alors le prix vaut 1200
        assertThat(r.title()).isEqualTo("Boite de vitesse 407");
        assertThat(r.price()).isEqualByComparingTo(new BigDecimal("1200"));
    }

    @Test
    void laisseUnTitreSansPrix() {
        // Étant donné un titre sans prix, avec des chiffres de modèle
        String titre = "Pompe à eau golf 7 1.0 tsi";

        // Quand on sépare le prix du titre
        TitlePrice.Result r = TitlePrice.split(titre);

        // Alors rien ne change
        assertThat(r.title()).isEqualTo(titre);
        assertThat(r.price()).isNull();
    }
}
