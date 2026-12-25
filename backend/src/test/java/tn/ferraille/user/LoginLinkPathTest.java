package tn.ferraille.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LoginLinkPathTest {

    @Test
    void pageInterneConservee() {
        // Étant donné une page interne du site
        // Quand on prépare le lien de connexion
        // Alors la page est gardée telle quelle
        assertThat(LoginLinkService.safePath("/mes-annonces?src=email")).isEqualTo("/mes-annonces?src=email");
        assertThat(LoginLinkService.safePath("/r/abc")).isEqualTo("/r/abc");
    }

    @Test
    void lienExterneRemplace() {
        // Étant donné un lien vers un autre site ou une valeur vide
        // Quand on prépare le lien de connexion
        // Alors on ouvre l'espace vendeur à la place
        assertThat(LoginLinkService.safePath("https://exemple.com")).isEqualTo("/mes-annonces");
        assertThat(LoginLinkService.safePath("//exemple.com")).isEqualTo("/mes-annonces");
        assertThat(LoginLinkService.safePath(null)).isEqualTo("/mes-annonces");
    }
}
