package tn.ferraille.commande;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OrderRulesTest {

    @Test
    void seulsLesModesConnusSontAcceptes() {
        // Étant donné des modes saisis
        // Quand on les valide
        // Alors seuls livraison, louage et retrait passent, sans tenir compte de la casse
        assertThat(OrderRules.mode("louage")).isEqualTo(OrderRules.LOUAGE);
        assertThat(OrderRules.mode(" RETRAIT ")).isEqualTo(OrderRules.PICKUP);
        assertThat(OrderRules.mode("LIVRAISON")).isEqualTo(OrderRules.DELIVERY);
        assertThat(OrderRules.mode("avion")).isNull();
        assertThat(OrderRules.mode(null)).isNull();
    }

    @Test
    void chaqueModeADesMotsEnDialecte() {
        // Étant donné les trois modes
        // Quand on les décrit pour WhatsApp
        // Alors chacun a son texte et un mode inconnu renvoie vers le téléphone
        assertThat(OrderRules.modeArabic(OrderRules.LOUAGE)).contains("لواج");
        assertThat(OrderRules.modeArabic(OrderRules.PICKUP)).contains("ياخذها");
        assertThat(OrderRules.modeArabic(OrderRules.DELIVERY)).contains("توصيل");
        assertThat(OrderRules.modeArabic(null)).contains("التلفون");
    }

    @Test
    void lesTextesSontNettoyesEtLePrenomExtrait() {
        // Étant donné des saisies avec des espaces superflus
        // Quand on les nettoie
        // Alors les espaces sont réduits, la longueur bornée et le prénom isolé
        assertThat(OrderRules.text("  Sfax   centre ", 60)).isEqualTo("Sfax centre");
        assertThat(OrderRules.text("   ", 60)).isNull();
        assertThat(OrderRules.text("abcdef", 3)).isEqualTo("abc");
        assertThat(OrderRules.firstName(" Mohamed  Ali ")).isEqualTo("Mohamed");
        assertThat(OrderRules.token()).hasSize(24);
    }
}
