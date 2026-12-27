package tn.ferraille.whatsapp;

import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Envoi de messages modèles par l'API WhatsApp Cloud de Meta.
 * Inactif tant que le jeton et l'identifiant du numéro ne sont pas configurés.
 */
@Component
public class WhatsAppClient {

    public record Result(boolean sent, String error) {
    }

    private static final Logger log = LoggerFactory.getLogger(WhatsAppClient.class);

    private final String token;
    private final String phoneId;
    private final String language;
    private final RestClient restClient;

    public WhatsAppClient(@Value("${ferraille.whatsapp.token:}") String token,
                          @Value("${ferraille.whatsapp.phone-id:}") String phoneId,
                          @Value("${ferraille.whatsapp.language:ar}") String language) {
        this.token = token == null ? "" : token.trim();
        this.phoneId = phoneId == null ? "" : phoneId.trim();
        this.language = language;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.restClient = RestClient.builder().requestFactory(factory).baseUrl("https://graph.facebook.com/v21.0").build();
    }

    /**
     * Indique si l'envoi automatique est configuré.
     *
     * @return {@code true} si le jeton et le numéro sont renseignés
     */
    public boolean enabled() {
        return !token.isEmpty() && !phoneId.isEmpty();
    }

    /**
     * Convertit un numéro saisi par un vendeur au format international attendu par WhatsApp.
     *
     * @param raw le numéro tel que saisi
     * @return le numéro en chiffres avec l'indicatif, ou {@code null} s'il est inutilisable
     */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String digits = raw.replaceAll("[^0-9]", "");
        if (digits.startsWith("00")) {
            digits = digits.substring(2);
        }
        if (digits.length() == 8) {
            digits = "216" + digits;
        }
        return digits.length() >= 10 && digits.length() <= 15 ? digits : null;
    }

    /**
     * Envoie un message modèle avec un bouton lien dynamique.
     *
     * @param to          le numéro au format international, chiffres uniquement
     * @param template    le nom du modèle approuvé par Meta
     * @param bodyParams  les valeurs des variables du texte, dans l'ordre
     * @param buttonParam la fin d'URL du bouton, ou {@code null} si le modèle n'a pas de bouton dynamique
     * @return le résultat de l'envoi
     */
    public Result sendTemplate(String to, String template, List<String> bodyParams, String buttonParam) {
        return sendTemplate(to, template, bodyParams, List.of(), buttonParam);
    }

    /**
     * Envoie un message modèle avec des boutons de réponse rapide suivis d'un bouton lien dynamique.
     *
     * @param to            le numéro au format international, chiffres uniquement
     * @param template      le nom du modèle approuvé par Meta
     * @param bodyParams    les valeurs des variables du texte, dans l'ordre
     * @param quickReplies  les charges utiles des boutons de réponse rapide, dans l'ordre du modèle
     * @param buttonParam   la fin d'URL du bouton lien placé après les réponses rapides, ou {@code null}
     * @return le résultat de l'envoi
     */
    public Result sendTemplate(String to, String template, List<String> bodyParams, List<String> quickReplies,
                               String buttonParam) {
        if (!enabled()) {
            return new Result(false, "non configuré");
        }
        Map<String, Object> payload = Map.of(
                "messaging_product", "whatsapp",
                "to", to,
                "type", "template",
                "template", Map.of("name", template, "language", Map.of("code", language),
                        "components", components(bodyParams, quickReplies, buttonParam)));
        return post(payload);
    }

    static List<Map<String, Object>> components(List<String> bodyParams, List<String> quickReplies, String buttonParam) {
        List<Map<String, Object>> components = new java.util.ArrayList<>();
        components.add(Map.of("type", "body", "parameters", bodyParams.stream()
                .map(p -> Map.<String, Object>of("type", "text", "text", clean(p))).toList()));
        for (int i = 0; i < quickReplies.size(); i++) {
            components.add(Map.of("type", "button", "sub_type", "quick_reply", "index", String.valueOf(i),
                    "parameters", List.of(Map.of("type", "payload", "payload", quickReplies.get(i)))));
        }
        if (buttonParam != null) {
            components.add(Map.of("type", "button", "sub_type", "url", "index", String.valueOf(quickReplies.size()),
                    "parameters", List.of(Map.of("type", "text", "text", buttonParam))));
        }
        return components;
    }

    private Result post(Map<String, Object> payload) {
        try {
            restClient.post().uri("/{id}/messages", phoneId)
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
            return new Result(true, null);
        } catch (HttpStatusCodeException e) {
            String body = e.getResponseBodyAsString();
            String error = "HTTP " + e.getStatusCode().value() + " " + (body.length() > 180 ? body.substring(0, 180) : body);
            log.warn("WHATSAPP envoi refusé : {}", error);
            return new Result(false, error);
        } catch (RestClientException e) {
            log.warn("WHATSAPP erreur réseau : {}", e.getMessage());
            return new Result(false, "réseau : " + e.getMessage());
        }
    }

    /**
     * Envoie un message modèle dont l'en-tête est une image chargée par Meta depuis une adresse publique.
     *
     * @param to         le numéro au format international, chiffres uniquement
     * @param template   le nom du modèle validé
     * @param imageUrl   l'adresse publique de l'image
     * @param bodyParams les variables du corps du message
     * @return le résultat de l'envoi
     */
    public Result sendImageTemplate(String to, String template, String imageUrl, List<String> bodyParams) {
        return sendImageTemplate(to, template, imageUrl, bodyParams, null);
    }

    /**
     * Envoie un message modèle dont l'en-tête est une image, avec un bouton lien dynamique.
     *
     * @param to          le numéro au format international, chiffres uniquement
     * @param template    le nom du modèle validé
     * @param imageUrl    l'adresse publique de l'image
     * @param bodyParams  les variables du corps du message
     * @param buttonParam la fin d'URL du bouton lien, ou {@code null} si le modèle n'a pas de bouton dynamique
     * @return le résultat de l'envoi
     */
    public Result sendImageTemplate(String to, String template, String imageUrl, List<String> bodyParams,
                                    String buttonParam) {
        if (!enabled()) {
            return new Result(false, "non configuré");
        }
        List<Map<String, Object>> components = new java.util.ArrayList<>();
        components.add(Map.of("type", "header", "parameters",
                List.of(Map.of("type", "image", "image", Map.of("link", imageUrl)))));
        components.addAll(components(bodyParams, List.of(), buttonParam));
        Map<String, Object> payload = Map.of(
                "messaging_product", "whatsapp",
                "to", to,
                "type", "template",
                "template", Map.of("name", template, "language", Map.of("code", language), "components", components));
        return post(payload);
    }

    /**
     * Envoie un texte libre, autorisé seulement dans les 24 heures qui suivent le dernier message du contact.
     *
     * @param to   le numéro au format international, chiffres uniquement
     * @param text le texte à envoyer
     * @return le résultat de l'envoi
     */
    public Result sendText(String to, String text) {
        if (!enabled()) {
            return new Result(false, "non configuré");
        }
        Map<String, Object> payload = Map.of("messaging_product", "whatsapp", "to", to, "type", "text",
                "text", Map.of("preview_url", true, "body", text));
        return post(payload);
    }

    /**
     * Image ou document téléchargé depuis WhatsApp.
     *
     * @param bytes       le contenu
     * @param contentType le type annoncé par Meta
     */
    public record Media(byte[] bytes, String contentType) {
    }

    /**
     * Télécharge un média reçu par le webhook.
     *
     * @param mediaId l'identifiant du média
     * @return le média, ou {@code null} s'il est indisponible
     */
    public Media downloadMedia(String mediaId) {
        if (!enabled() || mediaId == null || !mediaId.matches("[0-9]{5,30}")) {
            return null;
        }
        try {
            com.fasterxml.jackson.databind.JsonNode info = restClient.get().uri("/{id}", mediaId)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .body(com.fasterxml.jackson.databind.JsonNode.class);
            String url = info == null ? null : info.path("url").asText(null);
            if (url == null || !url.startsWith("https://")) {
                return null;
            }
            org.springframework.http.ResponseEntity<byte[]> file = RestClient.create().get()
                    .uri(java.net.URI.create(url))
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .toEntity(byte[].class);
            String type = info.path("mime_type").asText("");
            if (type.isBlank() && file.getHeaders().getContentType() != null) {
                type = file.getHeaders().getContentType().toString();
            }
            return new Media(file.getBody(), type);
        } catch (RestClientException e) {
            log.warn("WHATSAPP média {} indisponible : {}", mediaId, e.getMessage());
            return null;
        }
    }

    private static String clean(String value) {
        String text = value == null ? "" : value.replaceAll("[\\r\\n\\t]+", " ").replaceAll(" {4,}", "   ").trim();
        return text.isEmpty() ? "-" : (text.length() > 120 ? text.substring(0, 119) + "…" : text);
    }
}
