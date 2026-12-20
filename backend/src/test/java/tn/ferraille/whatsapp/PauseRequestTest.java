package tn.ferraille.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PauseRequestTest {

    @Test
    void comprendLesVendeursQuiNeVeulentPlusDeDemandes() {
        // Étant donné des messages de vendeurs qui demandent d'arrêter
        // Quand on vérifie s'ils veulent une pause
        // Alors la demande est comprise, même dans une phrase
        assertThat(WhatsAppAssistant.wantsPause("stop")).isTrue();
        assertThat(WhatsAppAssistant.wantsPause("من غير ما تبعث")).isTrue();
        assertThat(WhatsAppAssistant.wantsPause("قلت لك من غير ما تبعث. على خاطر ما عنديش برشا قطايع")).isTrue();
        assertThat(WhatsAppAssistant.wantsPause("ma tab3ath chay")).isTrue();
    }

    @Test
    void neConfondPasUneReponseOrdinaire() {
        // Étant donné des réponses ordinaires de vendeurs
        // Quand on vérifie s'ils veulent une pause
        // Alors aucune pause n'est déclenchée
        assertThat(WhatsAppAssistant.wantsPause("ما عنديش")).isFalse();
        assertThat(WhatsAppAssistant.wantsPause("عندي القطعة، ابعثلي الرقم")).isFalse();
        assertThat(WhatsAppAssistant.wantsPause(null)).isFalse();
    }
}
