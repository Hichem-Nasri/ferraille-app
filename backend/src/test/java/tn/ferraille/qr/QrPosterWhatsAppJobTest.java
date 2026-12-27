package tn.ferraille.qr;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class QrPosterWhatsAppJobTest {

    @Test
    void lesAffichesNePartentQueEnJournee() {
        // Étant donné les heures de Tunis
        // Quand on décide si une affiche peut partir
        // Alors seules les heures de 9 h à 20 h sont permises
        assertThat(QrPosterWhatsAppJob.sendingHour(8)).isFalse();
        assertThat(QrPosterWhatsAppJob.sendingHour(9)).isTrue();
        assertThat(QrPosterWhatsAppJob.sendingHour(19)).isTrue();
        assertThat(QrPosterWhatsAppJob.sendingHour(20)).isFalse();
    }

    @Test
    void leVendeurEstSalueParSonPremierMot() {
        // Étant donné des noms de vendeurs, dont un absent
        // Quand on prépare la salutation
        // Alors on garde le premier mot, sans mise en forme, ou un mot neutre
        assertThat(QrPosterWhatsAppJob.greetingName("Casse El Ouardia")).isEqualTo("Casse");
        assertThat(QrPosterWhatsAppJob.greetingName("  *Mounir*  Ben Ali")).isEqualTo("Mounir");
        assertThat(QrPosterWhatsAppJob.greetingName(null)).isEqualTo("صديقنا");
    }

    @Test
    void leBoutonTelechargeLAfficheDuVendeur() {
        // Étant donné un vendeur
        // Quand on prépare le bouton de téléchargement
        // Alors il pointe vers l'image de son affiche
        assertThat(QrPosterWhatsAppJob.downloadButton(286L)).isEqualTo("286/affiche.png");
    }
}
