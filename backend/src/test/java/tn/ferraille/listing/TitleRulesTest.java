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

    @Test
    void garderLesMotsEnMinusculeAuMilieuDuTitre() {
        // Étant donné des titres où un mot corrigé est au milieu
        String bloc = "Bloc Moteur Renault Mégane";
        String carte = "A vendre Carte électronique du calculateur Moteur";

        // Quand on les corrige
        // Alors le mot reste en minuscule au milieu du titre
        assertThat(TitleRules.clean(bloc, "Renault", "Mégane")).isEqualTo("Bloc moteur Renault Mégane");
        assertThat(TitleRules.clean(carte, null, null)).isEqualTo("A vendre Carte électronique du calculateur moteur");
    }

    @Test
    void reparerUneVoitureAjouteeEnDouble() {
        // Étant donné un titre où la voiture a été ajoutée alors que le modèle y était déjà
        String titre = "Pièces 206 Peugeot 206";

        // Quand on le corrige
        String corrige = TitleRules.clean(titre, "Peugeot", "206");

        // Alors l'ajout en double disparaît
        assertThat(corrige).isEqualTo("Pièces 206");
        assertThat(TitleRules.clean("MAZDA BT50/ FORD RANGER", "Mazda", "BT50")).isEqualTo("Mazda BT50/ Ford ranger");
        assertThat(TitleRules.clean("injectuer 1.6 hdi", null, null)).isEqualTo("Injecteur 1.6 hdi");
    }
}
