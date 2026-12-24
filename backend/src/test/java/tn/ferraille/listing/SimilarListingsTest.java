package tn.ferraille.listing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

class SimilarListingsTest {

    @Test
    void nombreLimiteEtOrdreConserve() {
        // Étant donné une base qui trouve les pièces 9 puis 4 pour l'annonce 5
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ListingService listings = mock(ListingService.class);
        when(jdbc.queryForList(anyString(), eq(Long.class), eq(5L), eq(5L), eq(SimilarListings.MAX))).thenReturn(List.of(9L, 4L));
        when(listings.byIds(List.of(9L, 4L))).thenReturn(List.of());
        // Quand on demande 50 pièces similaires
        new SimilarListings(jdbc, listings).of(5L, 50);
        // Alors on en demande au plus 12, dans l'ordre trouvé par la base
        verify(jdbc).queryForList(anyString(), eq(Long.class), eq(5L), eq(5L), eq(12));
        verify(listings).byIds(List.of(9L, 4L));
        assertThat(SimilarListings.MAX).isEqualTo(12);
    }
}
