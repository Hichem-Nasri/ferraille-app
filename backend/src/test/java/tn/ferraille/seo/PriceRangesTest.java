package tn.ferraille.seo;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tn.ferraille.listing.Category;

class PriceRangesTest {

    @Test
    void calculeUneFourchetteParCategorie() {
        // Étant donné des annonces de moteur et d'éclairage, dont une sans prix
        List<Map.Entry<Category, BigDecimal>> prices = List.of(
                Map.entry(Category.MOTEUR, new BigDecimal("1500")),
                Map.entry(Category.MOTEUR, new BigDecimal("900.000")),
                Map.entry(Category.ECLAIRAGE, new BigDecimal("120")),
                new java.util.AbstractMap.SimpleEntry<>(Category.ECLAIRAGE, null));

        // Quand on calcule les fourchettes
        List<PriceRanges.Range> ranges = PriceRanges.of(prices);

        // Alors la catégorie la plus fournie vient en premier, avec son prix le plus bas et le plus haut
        assertThat(ranges).hasSize(2);
        assertThat(ranges.get(0).category()).isEqualTo(Category.MOTEUR);
        assertThat(PriceRanges.text(ranges.get(0))).isEqualTo("de 900 à 1500 DT");
        assertThat(PriceRanges.text(ranges.get(1))).isEqualTo("120 DT");
        assertThat(PriceRanges.lowest(ranges)).isEqualByComparingTo("120");
    }

    @Test
    void ignoreLesAnnoncesSansPrix() {
        // Étant donné des annonces sans prix
        List<Map.Entry<Category, BigDecimal>> prices = List.of(
                new java.util.AbstractMap.SimpleEntry<>(Category.MOTEUR, null),
                Map.entry(Category.MOTEUR, BigDecimal.ZERO));

        // Quand on calcule les fourchettes
        List<PriceRanges.Range> ranges = PriceRanges.of(prices);

        // Alors il n'y a aucune fourchette
        assertThat(ranges).isEmpty();
        assertThat(PriceRanges.lowest(ranges)).isNull();
    }
}
