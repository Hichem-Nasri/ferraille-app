package tn.ferraille.listing;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class SinceFilterTest {

    @Test
    void calculeLaDateDeDepartDuFiltre() {
        // Étant donné l'instant présent
        Instant now = Instant.parse("2026-12-28T12:00:00Z");

        // Quand on demande les annonces des 7 derniers jours
        Instant since = ListingSpecifications.since(7, now);

        // Alors on garde celles publiées depuis le 21 décembre à midi
        assertThat(since).isEqualTo(Instant.parse("2026-12-21T12:00:00Z"));
    }

    @Test
    void neFiltrePasSansNombreDeJours() {
        // Étant donné aucun nombre de jours, ou un nombre négatif
        // Quand on calcule la date de départ
        // Alors il n'y a pas de filtre
        assertThat(ListingSpecifications.since(null, Instant.now())).isNull();
        assertThat(ListingSpecifications.since(-3, Instant.now())).isNull();
    }
}
