package tn.ferraille.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class WeeklyReportTest {

    @Test
    void leBilanResumeLaSemaineDuVendeur() {
        // Étant donné un vendeur avec 4 pièces, 45 vues, 3 contacts, 6 demandes pour ses marques et 2 favoris
        EmailService.WeeklyReport report = new EmailService.WeeklyReport(4, 45, 3, 6, 2);

        // Quand on prépare l'email
        String title = report.title();
        String body = report.body();

        // Alors le sujet et le texte donnent les chiffres de la semaine
        assertThat(title).isEqualTo("📊 Ta semaine sur Ferraille : 45 vues, 3 contacts");
        assertThat(body).contains("Tes 4 pièces en ligne ont été vues 45 fois")
                .contains("3 clients t'ont contacté").contains("6 clients ont cherché")
                .contains("2 personnes ont mis tes pièces en favori");
    }

    @Test
    void leBilanResteJusteAuSingulierEtSansContact() {
        // Étant donné un vendeur avec une seule pièce, une vue et aucun contact, demande ni favori
        EmailService.WeeklyReport report = new EmailService.WeeklyReport(1, 1, 0, 0, 0);

        // Quand on prépare l'email
        String body = report.body();

        // Alors le texte est au singulier et ne parle ni de contact ni de demande
        assertThat(report.title()).isEqualTo("📊 Ta semaine sur Ferraille : 1 vue, 0 contact");
        assertThat(body).startsWith("Ta pièce en ligne a été vue 1 fois cette semaine.").doesNotContain("contacté").doesNotContain("ont cherché").doesNotContain("favori");
    }
}
