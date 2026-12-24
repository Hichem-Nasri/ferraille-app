package tn.ferraille.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class QrPosterEmailTest {

    @Test
    void emailAvecAfficheEtSignature() {
        // Étant donné un vendeur avec un prénom
        // Quand on construit l'email de son affiche QR
        EmailContent.Email email = EmailContent.qrPoster("Hédi", "https://f.tn/casse/5?src=email", "https://f.tn/stop");
        // Alors il est en arabe, montre l'affiche jointe, le lien de sa page et la signature
        assertThat(email.subject()).isEqualTo("أفيش الـ QR متاعك على Ferraille");
        assertThat(email.html()).contains("dir=\"rtl\"").contains("عسلامة Hédi،").contains("cid:affiche")
                .contains("https://f.tn/casse/5?src=email").contains("فريق Ferraille").contains("https://f.tn/stop");
        assertThat(email.text()).contains("بلاش وبلا عمولة.");
    }
}
