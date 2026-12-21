package tn.ferraille.listing;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ListingCleanupTest {

    @Test
    void retireLesNumerosDeTelephone() {
        // Étant donné des textes avec un numéro tunisien, sous plusieurs formes
        // Quand on retire les numéros
        // Alors le texte reste, sans le numéro
        assertThat(ListingCleanup.withoutPhones("Pièces d'origine Renault Mégane 4 58189432 TCE")).isEqualTo("Pièces d'origine Renault Mégane 4 TCE");
        assertThat(ListingCleanup.withoutPhones("Boite vitesse polo 5 6 7 Num tel: 24387243")).isEqualTo("Boite vitesse polo 5 6 7");
        assertThat(ListingCleanup.withoutPhones("Cache chaine Golf 4 Polo 6 26 073 643 Kamel")).isEqualTo("Cache chaine Golf 4 Polo 6 Kamel");
        assertThat(ListingCleanup.withoutPhones("Moteur 1.6 hdi +216 98 362 493")).isEqualTo("Moteur 1.6 hdi");
    }

    @Test
    void neTouchePasAuxReferencesNiAuxAnnees() {
        // Étant donné des textes avec des références, des années et des cylindrées
        // Quand on retire les numéros
        // Alors rien ne change
        assertThat(ListingCleanup.withoutPhones("Bague spirale ref: 5k0953569AS")).isEqualTo("Bague spirale ref: 5k0953569AS");
        assertThat(ListingCleanup.withoutPhones("Injecteur 0445110351 Peugeot 2008 1.6 HDi")).isEqualTo("Injecteur 0445110351 Peugeot 2008 1.6 HDi");
        assertThat(ListingCleanup.withoutPhones("98362493")).isEqualTo("98362493");
        assertThat(ListingCleanup.withoutPhones("Phare Volkswagen Polo 2012 2017")).isEqualTo("Phare Volkswagen Polo 2012 2017");
    }

    @Test
    void reconnaitLesPrixDeRemplissage() {
        // Étant donné des prix saisis
        // Quand on vérifie si ce sont des prix de remplissage
        // Alors seuls les chiffres tous identiques à partir de 4 chiffres le sont
        assertThat(ListingCleanup.isPlaceholderPrice(new BigDecimal("1111.000"))).isTrue();
        assertThat(ListingCleanup.isPlaceholderPrice(new BigDecimal("111111"))).isTrue();
        assertThat(ListingCleanup.isPlaceholderPrice(new BigDecimal("99999"))).isTrue();
        assertThat(ListingCleanup.isPlaceholderPrice(new BigDecimal("111"))).isFalse();
        assertThat(ListingCleanup.isPlaceholderPrice(new BigDecimal("1100"))).isFalse();
        assertThat(ListingCleanup.isPlaceholderPrice(new BigDecimal("3200"))).isFalse();
        assertThat(ListingCleanup.isPlaceholderPrice(null)).isFalse();
    }
}
