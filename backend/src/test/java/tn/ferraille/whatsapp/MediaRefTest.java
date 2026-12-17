package tn.ferraille.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class MediaRefTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void unVocalDonneSaReference() throws Exception {
        // Étant donné un message vocal reçu sur WhatsApp
        var message = mapper.readTree("{\"type\":\"audio\",\"audio\":{\"id\":\"1234567890\",\"mime_type\":\"audio/ogg; codecs=opus\"}}");
        // Quand on extrait le média
        var ref = MediaRef.of(message);
        // Alors on obtient le type et l'identifiant
        assertThat(ref).contains(new MediaRef("audio", "1234567890"));
    }

    @Test
    void unTexteNaPasDeMedia() throws Exception {
        // Étant donné un message texte et un média à l'identifiant invalide
        var texte = mapper.readTree("{\"type\":\"text\",\"text\":{\"body\":\"salut\"}}");
        var invalide = mapper.readTree("{\"type\":\"image\",\"image\":{\"id\":\"../x\"}}");
        // Quand on extrait le média
        // Alors aucun média n'est retenu
        assertThat(MediaRef.of(texte)).isEmpty();
        assertThat(MediaRef.of(invalide)).isEmpty();
    }
}
