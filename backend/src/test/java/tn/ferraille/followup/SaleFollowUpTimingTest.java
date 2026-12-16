package tn.ferraille.followup;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import tn.ferraille.notification.SentMessagesController;

class SaleFollowUpTimingTest {

    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");

    @Test
    void lAcheteurEstRelanceDeuxJoursApresLaReponse() {
        // Étant donné des réponses de vendeurs à différentes dates
        Instant hier = NOW.minus(Duration.ofDays(1));
        Instant ilYaTroisJours = NOW.minus(Duration.ofDays(3));
        Instant ilYaUnMois = NOW.minus(Duration.ofDays(30));

        // Quand on vérifie si la relance est due
        // Alors seule la réponse d'il y a trois jours déclenche la relance
        assertThat(SaleFollowUpService.due(hier, NOW)).isFalse();
        assertThat(SaleFollowUpService.due(ilYaTroisJours, NOW)).isTrue();
        assertThat(SaleFollowUpService.due(ilYaUnMois, NOW)).isFalse();
        assertThat(SaleFollowUpService.due(null, NOW)).isFalse();
    }

    @Test
    void lesNouveauxEmailsSontNommesPourLAdmin() {
        // Étant donné les pages des nouveaux emails
        // Quand on les classe
        // Alors l'admin voit leur rôle
        assertThat(SentMessagesController.emailType("/suivi/abc")).isEqualTo("Suivi de vente");
        assertThat(SentMessagesController.emailType("/demandes")).isEqualTo("Réponse d'un vendeur");
    }
}
