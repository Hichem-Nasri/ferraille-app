package tn.ferraille.listing;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TitleRulesTest {

    @Test
    void corrigeLesFautesCourantes() {
        // Étant donné des titres avec des fautes fréquentes
        String moteur = "Mouteur yamaha30 carré";
        String demarreur = "demareur clio";
        String choc = "parchoc avant 208";

        // Quand on les corrige
        // Alors les mots sont bien orthographiés
        assertThat(TitleRules.clean(moteur, null, null)).isEqualTo("Moteur Yamaha 30 carré");
        assertThat(TitleRules.clean(demarreur, null, null)).isEqualTo("Démarreur clio");
        assertThat(TitleRules.clean(choc, null, null)).isEqualTo("Pare-chocs avant 208");
    }

    @Test
    void ajouteLaVoitureAUnTitreVide() {
        // Étant donné un titre qui ne contient que la pièce
        String titre = "Démarreur";

        // Quand on le corrige avec la voiture de l'annonce
        String corrige = TitleRules.clean(titre, "Renault", "Clio");

        // Alors la voiture est ajoutée
        assertThat(corrige).isEqualTo("Démarreur Renault Clio");
        assertThat(TitleRules.clean("Moteur", "Autre", "Autre")).isEqualTo("Moteur");
    }

    @Test
    void baisseLesMajusculesSansToucherAuxSigles() {
        // Étant donné un titre tout en majuscules
        String titre = "ALTERNATEUR BMW E46 320D";

        // Quand on le corrige
        String corrige = TitleRules.clean(titre, "BMW", "Série 3");

        // Alors les sigles et références restent en majuscules
        assertThat(corrige).isEqualTo("Alternateur BMW E46 320D");
    }

    @Test
    void laisseLesTitresCorrectsEtArabes() {
        // Étant donné un titre déjà correct et un titre en arabe
        String correct = "Phare Volkswagen Golf";
        String arabe = "موتور 406";

        // Quand on les corrige
        // Alors ils ne changent pas
        assertThat(TitleRules.clean(correct, "Volkswagen", "Golf")).isEqualTo(correct);
        assertThat(TitleRules.clean(arabe, "Peugeot", "406")).isEqualTo(arabe);
        assertThat(TitleRules.key("Phare  VW-Golf !")).isEqualTo(TitleRules.key("phare vw golf"));
    }
}
