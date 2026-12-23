package tn.ferraille.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class WelcomeEmailTest {

    @Test
    void bienvenueAvecLesEtapes() {
        // Étant donné un nouvel inscrit
        // Quand on construit l'email de bienvenue
        // Alors il est salué par son prénom, avec les étapes et les liens
        EmailContent.Email email = EmailContent.welcome("Sami", "https://f.tn/publier", "https://f.tn/profil", "https://f.tn/demandes", "https://f.tn/stop");
        assertThat(email.subject()).isEqualTo("Bienvenue sur Ferraille 👋");
        assertThat(email.html()).contains("Bonjour Sami,").contains("1. Publie ta première pièce").contains("https://f.tn/publier")
                .contains("https://f.tn/profil").contains("https://f.tn/stop");
        assertThat(email.text()).contains("Publier une pièce : https://f.tn/publier");
    }

    @Test
    void rappelAvecLesChiffresDeLaSemaine() {
        // Étant donné un inscrit sans pièce et l'activité de la semaine
        // Quand on construit le rappel
        // Alors il cite les contacts et les demandes de la semaine
        EmailContent.Email email = EmailContent.firstListingReminder("", 42, 9, "https://f.tn/publier", "https://f.tn/stop");
        assertThat(email.html()).contains("Bonjour,").contains("42 fois").contains("9 demandes").contains("Publier ma première pièce");
    }
}
