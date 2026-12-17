package tn.ferraille.whatsapp;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Optional;
import java.util.Set;

/**
 * Référence d'un média (vocal, photo, vidéo, document) reçu sur WhatsApp.
 *
 * @param type le type WhatsApp du média
 * @param id   l'identifiant du média chez Meta
 */
public record MediaRef(String type, String id) {

    private static final Set<String> TYPES = Set.of("audio", "image", "video", "document", "sticker");

    /**
     * Extrait la référence du média d'un message reçu par le webhook.
     *
     * @param message le message WhatsApp
     * @return la référence, ou vide si le message ne contient pas de média
     */
    public static Optional<MediaRef> of(JsonNode message) {
        String type = message.path("type").asText("");
        if (!TYPES.contains(type)) {
            return Optional.empty();
        }
        String id = message.path(type).path("id").asText("");
        return id.matches("[0-9]{5,30}") ? Optional.of(new MediaRef(type, id)) : Optional.empty();
    }
}
