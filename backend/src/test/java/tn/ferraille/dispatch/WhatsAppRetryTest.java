package tn.ferraille.dispatch;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class WhatsAppRetryTest {

    @Test
    void unModeleEnAttenteOuUneCoupureSontRetentes() {
        // Étant donné des refus passagers de WhatsApp
        String modeleNonApprouve = "HTTP 404 {\\"error\\":{\\"code\\":132001,\\"message\\":\\"Template name does not exist\\"}}";
        String paiement = "HTTP 400 {\\"error\\":{\\"code\\":131042}}";
        String reseau = "réseau : timeout";

        // Quand on décide s'il faut retenter
        // Alors l'envoi sera refait plus tard
        assertThat(DispatchService.retryable(modeleNonApprouve)).isTrue();
        assertThat(DispatchService.retryable(paiement)).isTrue();
        assertThat(DispatchService.retryable(reseau)).isTrue();
    }

    @Test
    void unNumeroInvalideNEstPasRetente() {
        // Étant donné un refus définitif
        String numeroInvalide = "HTTP 400 {\\"error\\":{\\"code\\":131026,\\"message\\":\\"Receiver is incapable\\"}}";

        // Quand on décide s'il faut retenter
        // Alors l'erreur est gardée
        assertThat(DispatchService.retryable(numeroInvalide)).isFalse();
        assertThat(DispatchService.retryable(null)).isFalse();
    }
}
