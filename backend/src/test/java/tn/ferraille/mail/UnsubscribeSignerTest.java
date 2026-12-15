package tn.ferraille.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class UnsubscribeSignerTest {

    @Test
    void signatureDuBonUtilisateurEstValide() {
        // Étant donné un lien de désinscription signé pour l'utilisateur 42
        UnsubscribeSigner signer = new UnsubscribeSigner("secret-du-serveur");
        String signature = signer.sign(42L);

        // Quand on vérifie le lien
        boolean ok = signer.verify(42L, signature);

        // Alors il est accepté
        assertThat(ok).isTrue();
    }

    @Test
    void signatureNePeutPasServirPourUnAutreUtilisateur() {
        // Étant donné la signature de l'utilisateur 42
        UnsubscribeSigner signer = new UnsubscribeSigner("secret-du-serveur");
        String signature = signer.sign(42L);

        // Quand quelqu'un l'utilise pour désinscrire l'utilisateur 43
        boolean ok = signer.verify(43L, signature);

        // Alors le lien est refusé
        assertThat(ok).isFalse();
    }
}
