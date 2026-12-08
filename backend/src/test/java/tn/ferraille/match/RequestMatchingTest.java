package tn.ferraille.match;

import org.junit.jupiter.api.Test;
import tn.ferraille.match.RequestMatching.Verdict;

import static org.assertj.core.api.Assertions.assertThat;

class RequestMatchingTest {

    @Test
    void memePieceEtMemeVoitureCorrespondent() {
        // Étant donné une demande de pompe de direction pour Clio et une annonce de pompe assistée Clio
        String demande = "Pompe de direction assistée";
        String annonce = "Pompe assistée clio bombé";

        // Quand on les compare
        Verdict verdict = RequestMatching.compare("Renault", "Clio 2", 2004, null, demande,
                "Renault", "Clio", null, null, "AUTRE", annonce);

        // Alors la correspondance est forte
        assertThat(verdict).isEqualTo(Verdict.STRONG);
    }

    @Test
    void autreMarqueNeCorrespondPas() {
        // Étant donné une demande pour Peugeot et une annonce pour Renault
        String demande = "Phare avant gauche";

        // Quand on les compare
        Verdict verdict = RequestMatching.compare("Peugeot", "208", null, "ECLAIRAGE", demande,
                "Renault", "Clio", null, null, "ECLAIRAGE", "Phare avant Clio");

        // Alors il n'y a pas de correspondance
        assertThat(verdict).isEqualTo(Verdict.NONE);
    }

    @Test
    void generationsDifferentesNeCorrespondentPas() {
        // Étant donné une demande pour Polo 5 et une annonce pour Polo 6
        String demande = "Feu arrière";

        // Quand on les compare
        Verdict verdict = RequestMatching.compare("Volkswagen", "Polo 5", null, null, demande,
                "Volkswagen", "Polo 6", null, null, "ECLAIRAGE", "Feux arrière Polo 6");

        // Alors il n'y a pas de correspondance
        assertThat(verdict).isEqualTo(Verdict.NONE);
    }

    @Test
    void synonymesDePieceSontReconnus() {
        // Étant donné une demande d'optique et une annonce de phare
        String demande = "Optique avant droite";

        // Quand on les compare
        Verdict verdict = RequestMatching.compare("Peugeot", "208", null, null, demande,
                "Peugeot", "208", 2012, 2019, "ECLAIRAGE", "Phares avant 208");

        // Alors la correspondance est forte
        assertThat(verdict).isEqualTo(Verdict.STRONG);
    }

    @Test
    void memeCategorieSansMotCommunEstFaible() {
        // Étant donné une demande et une annonce de la même catégorie sans mot commun
        String demande = "قطعة للموتور";

        // Quand on les compare
        Verdict verdict = RequestMatching.compare("Peugeot", "406", null, "MOTEUR", demande,
                "Peugeot", "406", null, null, "MOTEUR", "Moteur Peugeot 406");

        // Alors la correspondance est faible
        assertThat(verdict).isEqualTo(Verdict.WEAK);
    }

    @Test
    void anneeHorsPlageNeCorrespondPas() {
        // Étant donné une demande pour une Golf de 2015 et une annonce compatible 1998-2004
        String demande = "Cache chaîne";

        // Quand on les compare
        Verdict verdict = RequestMatching.compare("Volkswagen", "Golf", 2015, null, demande,
                "Volkswagen", "Golf 4", 1998, 2004, "MOTEUR", "Cache chaine golf 4");

        // Alors il n'y a pas de correspondance
        assertThat(verdict).isEqualTo(Verdict.NONE);
    }

    @Test
    void autrePieceMemeVoitureNeCorrespondPas() {
        // Étant donné une demande de radiateur et une annonce de poignée de porte pour la même voiture
        String demande = "Radiateur";

        // Quand on les compare
        Verdict verdict = RequestMatching.compare("Volkswagen", "Polo 4", null, "MOTEUR", demande,
                "Volkswagen", "Polo 4", null, null, "INTERIEUR", "Poignée de porte intérieure Polo 4");

        // Alors il n'y a pas de correspondance
        assertThat(verdict).isEqualTo(Verdict.NONE);
    }
}
