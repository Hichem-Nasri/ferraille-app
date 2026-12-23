package tn.ferraille.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NotificationPageReadTest {

    @Test
    void lAdresseOuverteDepuisWhatsAppPerdSesParametres() {
        // Étant donné une page ouverte depuis un lien WhatsApp avec des paramètres de suivi
        String url = "/ma-demande/AbC123?src=whatsapp#offres";

        // Quand on calcule le chemin comparé aux notifications
        String chemin = NotificationService.pagePath(url);

        // Alors seuls le chemin et le jeton restent
        assertThat(chemin).isEqualTo("/ma-demande/AbC123");
    }

    @Test
    void uneAdresseVideOuExterneNeMarqueRien() {
        // Étant donné des adresses vides ou hors du site
        String vide = " ";
        String externe = "https://exemple.com/piece/1";

        // Quand on calcule leur chemin
        String cheminVide = NotificationService.pagePath(vide);
        String cheminExterne = NotificationService.pagePath(externe);

        // Alors aucun chemin n'est retenu
        assertThat(cheminVide).isNull();
        assertThat(cheminExterne).isNull();
    }

    @Test
    void seulesLesPagesAJetonSeMarquentSansConnexion() {
        // Étant donné une page de suivi et une page d'annonce
        String suivi = "/suivi/xyz";
        String annonce = "/piece/208";

        // Quand on vérifie si elles contiennent un jeton secret
        boolean suiviSecret = NotificationService.secretPage(suivi);
        boolean annonceSecrete = NotificationService.secretPage(annonce);

        // Alors seule la page de suivi peut être marquée sans connexion
        assertThat(suiviSecret).isTrue();
        assertThat(annonceSecrete).isFalse();
    }
}
