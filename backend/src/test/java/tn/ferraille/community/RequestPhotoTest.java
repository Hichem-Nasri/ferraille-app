package tn.ferraille.community;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RequestPhotoTest {

    @Test
    void seulesLesPhotosEnvoyeesSurLeSiteSontAcceptees() {
        // Étant donné une photo envoyée sur Ferraille et des adresses étrangères
        String photo = "/uploads/2026-12/3f2a9c1e-8b7d-4c2a-9e1f-0a1b2c3d4e5f.jpg";

        // Quand on vérifie la photo d'une demande
        // Alors seule l'image du site est gardée
        assertThat(CommunityService.uploadedPhoto(photo)).isEqualTo(photo);
        assertThat(CommunityService.uploadedPhoto("https://exemple.com/x.jpg")).isNull();
        assertThat(CommunityService.uploadedPhoto("/uploads/../../etc/passwd")).isNull();
        assertThat(CommunityService.uploadedPhoto("  ")).isNull();
        assertThat(CommunityService.uploadedPhoto(null)).isNull();
    }
}
