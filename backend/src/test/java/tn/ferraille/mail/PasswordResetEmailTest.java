package tn.ferraille.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordResetEmailTest {

    @Test
    void emailAvecLienEtDelai() {
        // Étant donné un lien de réinitialisation
        String link = "https://ferraille-tn.com/mot-de-passe/abc_DEF-123";
        // Quand on construit l'email
        EmailContent.Email email = EmailContent.passwordReset("Oussema", link);
        // Alors il contient le lien, le prénom et la durée de validité
        assertThat(email.subject()).isEqualTo("Ton nouveau mot de passe Ferraille");
        assertThat(email.html()).contains(link).contains("Bonjour Oussema,").contains("1 heure");
        assertThat(email.text()).contains(link);
    }
}
