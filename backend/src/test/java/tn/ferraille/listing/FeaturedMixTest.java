package tn.ferraille.listing;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class FeaturedMixTest {

    @Test
    void placeAuPlusTroisAnnoncesALaUneEnTete() {
        // Étant donné 20 annonces récentes et 17 annonces à la une
        List<Long> recent = java.util.stream.LongStream.rangeClosed(1, 20).boxed().toList();
        List<Long> featured = java.util.stream.LongStream.rangeClosed(101, 117).boxed().toList();

        // Quand on mélange la première page
        List<Long> page = FeaturedMix.mix(recent, featured, 3, new Random(1), id -> id);

        // Alors seules trois annonces à la une passent en tête et les 20 récentes suivent dans l'ordre
        assertThat(page).hasSize(23);
        assertThat(page.subList(0, 3)).allMatch(id -> id > 100);
        assertThat(page.subList(3, 23)).containsExactlyElementsOf(recent);
    }

    @Test
    void neDoublePasUneAnnonceDejaRecente() {
        // Étant donné une annonce à la une qui est aussi parmi les plus récentes
        List<Long> recent = List.of(5L, 4L, 3L);
        List<Long> featured = List.of(4L);

        // Quand on mélange la première page
        List<Long> page = FeaturedMix.mix(recent, featured, 3, new Random(1), id -> id);

        // Alors elle n'apparaît qu'une fois, en tête
        assertThat(page).containsExactly(4L, 5L, 3L);
    }

    @Test
    void laisseLaPageIntacteSansAnnonceALaUne() {
        // Étant donné aucune annonce à la une
        List<Long> recent = List.of(3L, 2L, 1L);

        // Quand on mélange la première page
        List<Long> page = FeaturedMix.mix(recent, List.of(), 3, new Random(1), id -> id);

        // Alors l'ordre chronologique est conservé
        assertThat(page).containsExactly(3L, 2L, 1L);
    }
}
