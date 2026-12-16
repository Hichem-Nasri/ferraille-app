package tn.ferraille.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EmailTypeTest {

    @Test
    void chaqueEmailEstClasseSelonSaPage() {
        // Étant donné les pages ciblées par les différents emails
        String recap = "/rattrapage";
        String demande = "/r/abcdefghijklmnop";
        String piste = "/demande-piste/79";
        String annonce = "/piece/208";

        // Quand on classe les emails
        String t1 = SentMessagesController.emailType(recap);
        String t2 = SentMessagesController.emailType(demande);
        String t3 = SentMessagesController.emailType(piste);
        String t4 = SentMessagesController.emailType(annonce);

        // Alors chacun a un nom lisible pour l'admin
        assertThat(t1).isEqualTo("Récapitulatif des demandes");
        assertThat(t2).isEqualTo("Demande de client");
        assertThat(t3).isEqualTo("Piste pour l'acheteur");
        assertThat(t4).isEqualTo("Annonce");
    }

    @Test
    void pageInconnueEstClasseeAutre() {
        // Étant donné un email sans page
        String url = null;

        // Quand on le classe
        String type = SentMessagesController.emailType(url);

        // Alors il est classé « Autre »
        assertThat(type).isEqualTo("Autre");
    }
}
