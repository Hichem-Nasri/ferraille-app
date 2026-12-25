package tn.ferraille.dispatch;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class WhatsAppTargetingTest {

    @Test
    void vendeurCibleSansReponseRecoitUnWhatsApp() {
        // Étant donné un vendeur qui n'a jamais répondu mais vend la marque demandée
        // Quand on décide de l'envoi
        // Alors il reçoit le WhatsApp, une fois par jour au plus
        assertThat(DispatchService.whatsAppAllowed(false, true, 0)).isTrue();
        assertThat(DispatchService.dailyLimit(false)).isEqualTo(1);
    }

    @Test
    void vendeurHorsMarqueSansReponseNeRecoitRien() {
        // Étant donné un vendeur qui n'a jamais répondu et ne vend pas la marque demandée
        // Quand on décide de l'envoi
        // Alors aucun WhatsApp ne part
        assertThat(DispatchService.whatsAppAllowed(false, false, 0)).isFalse();
    }

    @Test
    void vendeurFiableGardeDeuxWhatsAppParJour() {
        // Étant donné un vendeur qui a déjà répondu « je l'ai »
        // Quand on décide de l'envoi, même hors de sa marque
        // Alors il reçoit le WhatsApp, deux fois par jour au plus
        assertThat(DispatchService.whatsAppAllowed(true, false, 2)).isTrue();
        assertThat(DispatchService.dailyLimit(true)).isEqualTo(2);
    }

    @Test
    void troisDemandesIgnoreesArretentWhatsApp() {
        // Étant donné un vendeur qui a ignoré ses 3 derniers WhatsApp
        // Quand on décide de l'envoi
        // Alors il ne reçoit plus de WhatsApp, même s'il est fiable ou ciblé
        assertThat(DispatchService.whatsAppAllowed(true, true, 3)).isFalse();
    }

    @Test
    void rienLaNuit() {
        // Étant donné les heures de Tunis
        // Quand on regarde si l'on peut envoyer
        // Alors rien ne part de 21 h à 8 h
        assertThat(DispatchService.quietHour(21)).isTrue();
        assertThat(DispatchService.quietHour(2)).isTrue();
        assertThat(DispatchService.quietHour(7)).isTrue();
        assertThat(DispatchService.quietHour(8)).isFalse();
        assertThat(DispatchService.quietHour(20)).isFalse();
    }
}
