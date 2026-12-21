package tn.ferraille.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SellerNotifierTest {

    @Test
    void unSeulWhatsAppParConversationEtParJour() {
        // Étant donné des envois déjà faits
        // Quand on vérifie si un nouvel envoi est permis
        // Alors seule une conversation nouvelle sous la limite du jour est permise
        assertThat(SellerNotifier.allowed(0, 0)).isTrue();
        assertThat(SellerNotifier.allowed(1, 1)).isFalse();
        assertThat(SellerNotifier.allowed(0, SellerNotifier.MAX_PER_DAY)).isFalse();
    }

    @Test
    void leTitreTientSurUneLigneCourte() {
        // Étant donné des titres longs, vides ou avec des caractères de mise en forme
        String long80 = "Boîte de vitesses manuelle Volkswagen Golf 5 1.9 TDI en très bon état garantie";
        // Quand on prépare le sujet du message
        // Alors il est nettoyé et raccourci
        assertThat(SellerNotifier.subject("Phare *avant*\n droit")).isEqualTo("Phare avant droit");
        assertThat(SellerNotifier.subject(null)).isEqualTo("ton annonce");
        assertThat(SellerNotifier.subject(long80)).hasSizeLessThanOrEqualTo(60).endsWith("…");
    }

    @Test
    void leMessageRecuTientSurUneLigne() {
        // Étant donné un message sur plusieurs lignes et un message très long
        String long200 = "Salam ".repeat(40);
        // Quand on prépare l'extrait pour WhatsApp
        // Alors il tient sur une ligne et ne dépasse pas 120 caractères
        assertThat(SellerNotifier.excerpt("Mazel disponible ?\nAkher prix ?")).isEqualTo("Mazel disponible ? Akher prix ?");
        assertThat(SellerNotifier.excerpt("  ")).isEqualTo("…");
        assertThat(SellerNotifier.excerpt(long200)).hasSizeLessThanOrEqualTo(120).endsWith("…");
    }

    @Test
    void lesCodesSontCourtsEtUniques() {
        // Étant donné deux codes générés
        // Quand on les compare
        // Alors ils sont valides pour un lien et différents
        String a = SellerNotifier.newCode();
        String b = SellerNotifier.newCode();
        assertThat(a).matches("[A-Za-z0-9_-]{16}");
        assertThat(a).isNotEqualTo(b);
    }
}
