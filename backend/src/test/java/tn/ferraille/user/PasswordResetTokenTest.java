package tn.ferraille.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordResetTokenTest {

    @Test
    void jetonsUniquesEtHashStable() {
        // Étant donné deux jetons tirés au hasard
        String a = PasswordResetService.newToken();
        String b = PasswordResetService.newToken();
        // Quand on calcule leur empreinte
        String ha = PasswordResetService.hash(a);
        // Alors les jetons diffèrent, tiennent dans une URL et l'empreinte est stable sans contenir le jeton
        assertThat(a).isNotEqualTo(b).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(ha).hasSize(64).isEqualTo(PasswordResetService.hash(a)).doesNotContain(a);
    }
}
