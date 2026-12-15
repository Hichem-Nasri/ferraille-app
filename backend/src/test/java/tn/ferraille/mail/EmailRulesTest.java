package tn.ferraille.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EmailRulesTest {

    @Test
    void vraieAdresseEstAcceptee() {
        // Étant donné une adresse Gmail
        String adresse = "vendeur.casse@gmail.com";

        // Quand on vérifie si elle peut recevoir des notifications
        boolean ok = EmailRules.deliverable(adresse);

        // Alors elle est acceptée
        assertThat(ok).isTrue();
    }

    @Test
    void adresseDeDemonstrationEstRefusee() {
        // Étant donné une adresse de compte de démonstration
        String adresse = "demo3@demo.ferraille.tn";

        // Quand on vérifie si elle peut recevoir des notifications
        boolean ok = EmailRules.deliverable(adresse);

        // Alors elle est refusée
        assertThat(ok).isFalse();
    }

    @Test
    void adresseInvalideOuVideEstRefusee() {
        // Étant donné une adresse sans domaine et une adresse absente
        String invalide = "vendeur@gmail";

        // Quand on vérifie si elles peuvent recevoir des notifications
        boolean okInvalide = EmailRules.deliverable(invalide);
        boolean okVide = EmailRules.deliverable(null);

        // Alors les deux sont refusées
        assertThat(okInvalide).isFalse();
        assertThat(okVide).isFalse();
    }

    @Test
    void memeLienRecentNestPasRenvoye() {
        // Étant donné un email déjà parti pour la même page il y a moins de 6 heures
        boolean memeLienRecent = true;

        // Quand on se demande si on peut renvoyer
        boolean envoi = EmailRules.canSend(memeLienRecent, 1);

        // Alors l'email n'est pas renvoyé
        assertThat(envoi).isFalse();
    }

    @Test
    void limiteJournaliereBloqueLesEnvois() {
        // Étant donné un utilisateur qui a déjà reçu le maximum d'emails sur 24 heures
        int envoyesAujourdhui = EmailRules.MAX_PER_DAY;

        // Quand une nouvelle notification arrive
        boolean envoi = EmailRules.canSend(false, envoyesAujourdhui);

        // Alors l'email n'est pas envoyé
        assertThat(envoi).isFalse();
    }

    @Test
    void nouvellePageSousLaLimiteEstEnvoyee() {
        // Étant donné une notification pour une nouvelle page et peu d'emails envoyés
        int envoyesAujourdhui = 2;

        // Quand on se demande si on peut envoyer
        boolean envoi = EmailRules.canSend(false, envoyesAujourdhui);

        // Alors l'email part
        assertThat(envoi).isTrue();
    }
}
