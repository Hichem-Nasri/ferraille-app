package tn.ferraille.seo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import tn.ferraille.community.CommunityDtos.CasseCard;

class CassesSeoTest {

    private static CasseCard casse(String city, long pieces) {
        return new CasseCard(1L, "Casse", false, city, null, null, null, null, null, null, pieces, null, 0);
    }

    @Test
    void titreAvecChiffres() {
        // Étant donné 84 casses et 290 pièces
        // Quand on construit le titre
        // Alors il cite les chiffres
        assertThat(CassesSeo.title(null, 84, 290, "Ferraille")).isEqualTo("Casse auto Tunisie près de chez toi : 84 casses, 290 pièces | Ferraille");
        assertThat(CassesSeo.title("Sfax", 1, 1, "Ferraille")).isEqualTo("Casse auto Sfax : 1 casse, 1 pièce d'occasion | Ferraille");
        assertThat(CassesSeo.title("Gafsa", 0, 0, "Ferraille")).isEqualTo("Casse auto Gafsa : pièces d'occasion | Ferraille");
    }

    @Test
    void villesLesPlusRepresentees() {
        // Étant donné des casses dans plusieurs villes, avec des écritures différentes
        // Quand on cherche les villes principales
        // Alors elles sont regroupées et triées
        List<CasseCard> cards = List.of(casse("Tunis", 3), casse("tunis", 2), casse("Sfax", 1), casse("Sousse", 4), casse("Sousse", 0), casse("Tunis", 1));
        assertThat(CassesSeo.topCities(cards, 2)).containsExactly("Tunis", "Sousse");
        assertThat(CassesSeo.pieces(cards)).isEqualTo(11);
        assertThat(CassesSeo.description(null, List.of("Tunis", "Sousse"))).startsWith("Trouve une casse auto près de chez toi : Tunis, Sousse…");
    }

    @Test
    void introAvecLesMotsCherchesSurGoogle() {
        // Étant donné 3 casses à Bizerte avec 12 pièces
        // Quand on construit l'introduction
        // Alors elle cite la ville, les chiffres et les mots casse auto et ferrailleur
        String intro = CassesSeo.intro("Bizerte", 3, 12);
        assertThat(intro).startsWith("Tu cherches une casse auto à Bizerte ?")
                .contains("3 casses auto et ferrailleurs à Bizerte, avec 12 pièces détachées d'occasion en ligne");
        assertThat(CassesSeo.intro(null, 1, 0)).contains("1 casse auto et ferrailleur en Tunisie :");
    }
}
