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
    void memeCategorieSansPieceCommuneNeCorrespondPas() {
        // Étant donné une demande et une annonce de la même catégorie sans pièce commune
        String demande = "Capteur airbag porte avant";

        // Quand on les compare
        Verdict verdict = RequestMatching.compare("Renault", "Clio 4", null, "ELECTRICITE", demande,
                "Renault", "Clio", null, null, "ELECTRICITE", "Capteur accélérateur");

        // Alors il n'y a pas de correspondance
        assertThat(verdict).isEqualTo(Verdict.NONE);
    }

    @Test
    void motCommunHorsPieceNeSuffitPas() {
        // Étant donné une demande de vitre custode et une annonce de phare qui partagent le mot conducteur
        String demande = "Vitre custode avant gauche (côté conducteur)";

        // Quand on les compare
        Verdict verdict = RequestMatching.compare("Volkswagen", "Golf 7", null, null, demande,
                "Volkswagen", "Golf", null, null, "ECLAIRAGE", "Phare avant gauche côté conducteur Golf 7");

        // Alors il n'y a pas de correspondance
        assertThat(verdict).isEqualTo(Verdict.NONE);
    }

    @Test
    void generationDansLeTitreEstRespectee() {
        // Étant donné une demande de moteur Golf 3 et une annonce de moteur Golf 4 sans modèle précis
        String demande = "Moteur golf 3 essence";

        // Quand on les compare
        Verdict verdict = RequestMatching.compare("Volkswagen", "Golf 3", null, "MOTEUR", demande,
                "Volkswagen", "Golf", null, null, "MOTEUR", "Moteur golf 4 1.6 essence");

        // Alors il n'y a pas de correspondance
        assertThat(verdict).isEqualTo(Verdict.NONE);
    }

    @Test
    void memeMoteurMemeVoitureCorrespond() {
        // Étant donné une demande de moteur Golf 3 et une annonce de moteur Golf
        String demande = "Moteur golf 3 essence";

        // Quand on les compare
        Verdict verdict = RequestMatching.compare("Volkswagen", "Golf 3", null, "MOTEUR", demande,
                "Volkswagen", "Golf", null, null, "MOTEUR", "Moteur Volkswagen Golf");

        // Alors la correspondance est forte
        assertThat(verdict).isEqualTo(Verdict.STRONG);
    }

    @Test
    void motsComposesNeSeConfondentPas() {
        // Étant donné une demande de pare-soleil et une annonce de pare-chocs
        String demande = "Pare-soleil";

        // Quand on les compare
        Verdict verdict = RequestMatching.compare("BMW", "Serie 3", null, null, demande,
                "BMW", "Serie 3", null, null, "CARROSSERIE", "Pare-chocs avant");

        // Alors il n'y a pas de correspondance
        assertThat(verdict).isEqualTo(Verdict.NONE);
    }

    @Test
    void coteOpposeNeCorrespondPas() {
        // Étant donné une demande de fusée gauche et une annonce de fusée droite
        String demande = "Fusée avant gauche";

        // Quand on les compare
        Verdict verdict = RequestMatching.compare("Peugeot", "301", null, null, demande,
                "Peugeot", "301", null, null, "TRAIN", "Fusée droite 301");

        // Alors il n'y a pas de correspondance
        assertThat(verdict).isEqualTo(Verdict.NONE);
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
