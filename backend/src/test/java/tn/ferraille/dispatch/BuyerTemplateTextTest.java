package tn.ferraille.dispatch;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BuyerTemplateTextTest {

    @Test
    void leTexteDuModeleTientSurUneLigneCourte() {
        // Étant donné une pièce décrite sur plusieurs lignes et une description très longue
        String longue = "Amortisseur arrière gauche et droit Peugeot 206 essence 1.4 en bon état avec coupelles";

        // Quand on prépare les variables du modèle WhatsApp
        String propre = DispatchService.templateText("Peugeot 206 ·\n*Amortisseur*", 70);
        String coupee = DispatchService.templateText(longue, 70);

        // Alors elles tiennent sur une ligne, sans mise en forme, et sont raccourcies
        assertThat(propre).isEqualTo("Peugeot 206 · Amortisseur");
        assertThat(coupee).hasSizeLessThanOrEqualTo(70).endsWith("…");
        assertThat(DispatchService.templateText(null, 40)).isEqualTo("…");
    }
}
