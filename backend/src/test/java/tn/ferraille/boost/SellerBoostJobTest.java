package tn.ferraille.boost;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class SellerBoostJobTest {

    private static final Instant NOW = Instant.parse("2026-12-27T10:00:00Z");

    @Test
    void unBoostEnCoursMetLesAnnoncesALaUne() {
        // Étant donné un vendeur boosté pour encore 14 jours
        // Quand on vérifie son boost
        // Alors il est actif
        assertThat(SellerBoostJob.active(NOW.plus(Duration.ofDays(14)), NOW)).isTrue();
    }

    @Test
    void unBoostExpireOuAbsentNeComptePlus() {
        // Étant donné un boost terminé et un vendeur jamais boosté
        // Quand on vérifie leur boost
        // Alors aucun n'est actif
        assertThat(SellerBoostJob.active(NOW.minusSeconds(1), NOW)).isFalse();
        assertThat(SellerBoostJob.active(null, NOW)).isFalse();
    }
}
