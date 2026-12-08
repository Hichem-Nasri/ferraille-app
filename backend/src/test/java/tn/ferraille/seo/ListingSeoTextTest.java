package tn.ferraille.seo;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ListingSeoTextTest {

    @Test
    void titreAjouteLaVoitureQuandElleManque() {
        // Étant donné une annonce dont le titre ne cite pas la voiture
        String titre = "Phare avant";

        // Quand on construit le titre pour Google
        String resultat = ListingSeoText.title(titre, "Peugeot", "208", "Tunis", "180 DT");

        // Alors la marque, le modèle, la ville et le prix apparaissent
        assertThat(resultat).isEqualTo("Phare avant Peugeot 208 occasion Tunis | 180 DT | Ferraille");
    }

    @Test
    void titreNeRepetePasLaVoitureDejaCitee() {
        // Étant donné un titre qui cite déjà le modèle
        String titre = "boîte de vitesse vw golf passat caddy 1.6 TDI";

        // Quand on construit le titre pour Google
        String resultat = ListingSeoText.title(titre, "Volkswagen", "Golf", "Tunis", "900 DT");

        // Alors le modèle n'est pas répété et la première lettre est en majuscule
        assertThat(resultat).isEqualTo("Boîte de vitesse vw golf passat caddy 1.6 TDI occasion Tunis | 900 DT | Ferraille");
    }

    @Test
    void titreSansVilleUtiliseTunisie() {
        // Étant donné une annonce sans ville ni véhicule
        String titre = "Jante alu 16 pouces";

        // Quand on construit le titre pour Google
        String resultat = ListingSeoText.title(titre, null, null, null, "Prix à discuter");

        // Alors la Tunisie sert de lieu
        assertThat(resultat).isEqualTo("Jante alu 16 pouces occasion Tunisie | Prix à discuter | Ferraille");
    }

    @Test
    void marqueDejaCiteeNEstPasRepetee() {
        // Étant donné un titre qui cite la marque mais pas le modèle
        String titre = "Moteur Renault";

        // Quand on cherche la voiture manquante
        String voiture = ListingSeoText.missingCar(titre, "Renault", "Clio 4");

        // Alors seul le modèle est ajouté
        assertThat(voiture).isEqualTo("Clio 4");
    }

    @Test
    void descriptionResteSous160Caracteres() {
        // Étant donné une annonce avec beaucoup de véhicules compatibles
        String vehicules = "Volkswagen Golf 4 (1998-2004), Volkswagen Polo 6 (2002-2009), Seat Ibiza (2002-2008)";

        // Quand on construit la description
        String resultat = ListingSeoText.description("Cache-chaîne", "Tunis", "45 DT", true, "Bon état", vehicules);

        // Alors elle tient en 160 caractères
        assertThat(resultat.length()).isLessThanOrEqualTo(160);
        assertThat(resultat).startsWith("Cache-chaîne d'occasion à Tunis : 45 DT, négociable. Bon état.");
    }

    @Test
    void prixADiscuterNEstPasDitNegociable() {
        // Étant donné une annonce sans prix
        String prix = "Prix à discuter";

        // Quand on construit la description
        String resultat = ListingSeoText.description("Polo 4", "Tunis", prix, true, "bon état", "");

        // Alors la mention « négociable » n'est pas répétée
        assertThat(resultat).isEqualTo("Polo 4 d'occasion à Tunis : Prix à discuter. Bon état. Contacte le vendeur sur WhatsApp, sans commission.");
    }

    @Test
    void modeleSansLettreNeFaitPasPlanter() {
        // Étant donné un modèle saisi avec seulement de la ponctuation
        String modele = "-";

        // Quand on cherche la voiture manquante
        String voiture = ListingSeoText.missingCar("Rétroviseur", "Kia", modele);

        // Alors la marque et le modèle sont ajoutés sans erreur
        assertThat(voiture).isEqualTo("Kia -");
    }
}
