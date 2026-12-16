package tn.ferraille.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NotificationStorableTest {

    @Test
    void pieceTrouveePourUnAcheteurVaDansSaBoite() {
        // Étant donné une notification qui mène à une annonce
        String url = "/piece/208";

        // Quand on décide si elle va dans la boîte du site
        boolean gardee = NotificationService.storable(url);

        // Alors elle est gardée
        assertThat(gardee).isTrue();
    }

    @Test
    void messageDeLEquipeSansLienVaDansLaBoite() {
        // Étant donné un message de l'équipe sans page à ouvrir
        String url = null;

        // Quand on décide si elle va dans la boîte du site
        boolean gardee = NotificationService.storable(url);

        // Alors elle est gardée
        assertThat(gardee).isTrue();
    }

    @Test
    void demandesDiscussionsEtAlertesAdminNeSontPasDoublees() {
        // Étant donné des notifications qui ont déjà leur place dans le site
        String demande = "/r/abcdefghijklmnop";
        String discussion = "/discussion/14";
        String admin = "/admin";

        // Quand on décide si elles vont dans la boîte du site
        boolean d = NotificationService.storable(demande);
        boolean c = NotificationService.storable(discussion);
        boolean a = NotificationService.storable(admin);

        // Alors aucune n'est doublée
        assertThat(d).isFalse();
        assertThat(c).isFalse();
        assertThat(a).isFalse();
    }
}
