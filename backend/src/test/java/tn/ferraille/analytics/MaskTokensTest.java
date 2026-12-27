package tn.ferraille.analytics;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MaskTokensTest {

    @Test
    void masqueLeJetonDuLienDeMotDePasse() {
        // Étant donné un lien de réinitialisation avec son jeton
        String path = "/mot-de-passe/AbCdEf123_-xyz";

        // Quand on le prépare pour les statistiques
        String masked = AnalyticsService.maskTokens(path);

        // Alors le jeton n'apparaît plus
        assertThat(masked).isEqualTo("/mot-de-passe/…");
    }

    @Test
    void masqueLesAutresLiensPersonnels() {
        // Étant donné des liens personnels de connexion, de demande et de réponse vendeur
        // Quand on les prépare pour les statistiques
        // Alors seul le type de lien reste visible
        assertThat(AnalyticsService.maskTokens("/c/tok123")).isEqualTo("/c/…");
        assertThat(AnalyticsService.maskTokens("/ma-demande/tok123")).isEqualTo("/ma-demande/…");
        assertThat(AnalyticsService.maskTokens("/r/tok123")).isEqualTo("/r/…");
        assertThat(AnalyticsService.maskTokens("/suivi/tok123/oui")).isEqualTo("/suivi/…");
    }

    @Test
    void laisseLesPagesPubliquesIntactes() {
        // Étant donné des pages publiques du site
        // Quand on les prépare pour les statistiques
        // Alors elles restent identiques
        assertThat(AnalyticsService.maskTokens("/piece/211/partie-mobile-feux-rouge-golf-7")).isEqualTo("/piece/211/partie-mobile-feux-rouge-golf-7");
        assertThat(AnalyticsService.maskTokens("/casses")).isEqualTo("/casses");
        assertThat(AnalyticsService.maskTokens("/connexion")).isEqualTo("/connexion");
        assertThat(AnalyticsService.maskTokens("/r")).isEqualTo("/r");
    }
}
