package tn.ferraille.analytics;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SlowInteractionRulesTest {

    @Test
    void retireIdentifiantsEtJetonsDuChemin() {
        // Étant donné des chemins avec identifiant, slug ou jeton
        String piece = "/piece/406/phare-volkswagen-golf?src=fb";
        String demande = "/ma-demande/AbCdEf1234567890XyZ";

        // Quand on les nettoie
        String p = SlowInteractionRules.cleanPath(piece);
        String d = SlowInteractionRules.cleanPath(demande);

        // Alors il ne reste que la forme générique
        assertThat(p).isEqualTo("/piece/:id/:id");
        assertThat(d).isEqualTo("/ma-demande/:id");
    }

    @Test
    void garderLesPagesGeneriquesLisibles() {
        // Étant donné une page par modèle
        String path = "/pieces-auto/volkswagen/golf";

        // Quand on la nettoie
        String clean = SlowInteractionRules.cleanPath(path);

        // Alors elle reste lisible
        assertThat(clean).isEqualTo("/pieces-auto/volkswagen/golf");
    }

    @Test
    void bornerLesValeursEnvoyees() {
        // Étant donné des valeurs inattendues
        String target = "<script>alert(1)</script> button.btn";

        // Quand on les nettoie
        String t = SlowInteractionRules.cleanTarget(target);

        // Alors seuls les caractères sûrs restent et les bornes sont appliquées
        assertThat(t).doesNotContain("<").contains("button.btn");
        assertThat(SlowInteractionRules.cleanEvent("hack")).isEqualTo("autre");
        assertThat(SlowInteractionRules.cleanDuration(999_999)).isEqualTo(10_000);
        assertThat(SlowInteractionRules.device("Mozilla/5.0 (iPhone) Mobile/15E148")).isEqualTo("mobile");
    }
}
