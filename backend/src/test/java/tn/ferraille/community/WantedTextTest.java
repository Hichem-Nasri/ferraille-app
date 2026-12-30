package tn.ferraille.community;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WantedTextTest {

    @Test
    void reconnaitUneRechercheEnFrancaisEtEnTunisien() {
        // Étant donné des titres d'acheteurs qui cherchent une pièce
        String francais = "Je cherche un clignoteur avant côté passager pour nissan terrano2 R20";
        String franco = "nlawej 3la phare golf 7";
        String arabe = "نلوج على مرايا كليو 4";

        // Quand on les analyse
        // Alors ils sont reconnus comme des recherches
        assertThat(WantedText.looksWanted(francais)).isTrue();
        assertThat(WantedText.looksWanted(franco)).isTrue();
        assertThat(WantedText.looksWanted(arabe)).isTrue();
    }

    @Test
    void laisseLesVraiesAnnoncesTranquilles() {
        // Étant donné des titres de pièces à vendre
        String moteur = "Moteur Peugeot 406 2.0 HDi";
        String phare = "Phare avant droit d'origine Kia Rio";

        // Quand on les analyse
        // Alors ils ne sont pas pris pour des recherches
        assertThat(WantedText.looksWanted(moteur)).isFalse();
        assertThat(WantedText.looksWanted(phare)).isFalse();
        assertThat(WantedText.looksWanted(null)).isFalse();
    }
}
