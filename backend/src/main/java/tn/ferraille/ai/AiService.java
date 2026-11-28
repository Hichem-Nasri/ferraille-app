package tn.ferraille.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import tn.ferraille.common.ApiException;
import tn.ferraille.listing.Category;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class AiService {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);
    private static final long MAX_BYTES = 6L * 1024 * 1024;
    private static final int HOURLY_LIMIT = 20;
    private static final Map<String, String> MEDIA = Map.of("image/jpeg", "image/jpeg", "image/png", "image/png",
            "image/webp", "image/webp");

    public record Identification(String part, String category, String make, String model, String condition,
                                 String confidence, String query, String note) {
    }

    private final String apiKey;
    private final String model;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final Map<String, Window> usage = new ConcurrentHashMap<>();

    public AiService(@Value("${ferraille.ai.anthropic-key:}") String apiKey,
                     @Value("${ferraille.ai.model:claude-haiku-5-5}") String model, ObjectMapper mapper) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.mapper = mapper;
    }

    public boolean enabled() {
        return !apiKey.isEmpty();
    }

    public Identification identify(MultipartFile file, String clientKey) throws IOException {
        if (!enabled()) {
            throw new ApiException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "La reconnaissance par photo n'est pas encore activée.");
        }
        String media = MEDIA.get(file.getContentType());
        if (media == null || file.getSize() > MAX_BYTES || file.isEmpty()) {
            throw ApiException.badRequest("Photo JPG, PNG ou WebP de 6 Mo maximum");
        }
        checkRate(clientKey);
        String categories = Arrays.stream(Category.values()).map(Enum::name).collect(Collectors.joining(", "));
        String prompt = """
                Tu es un expert en pièces automobiles d'occasion en Tunisie. Identifie la pièce sur la photo.
                Réponds UNIQUEMENT avec un objet JSON, sans texte autour, avec ces clés :
                "part" : nom court et précis de la pièce en français (ex. "Alternateur", "Phare avant gauche", "Boîte de vitesses manuelle") ;
                "category" : une valeur parmi %s ;
                "make" : la marque du véhicule si elle est lisible ou très probable, sinon null ;
                "model" : le modèle du véhicule si lisible ou très probable, sinon null ;
                "condition" : une valeur parmi NEUF, TRES_BON, BON, POUR_PIECES selon l'aspect ;
                "confidence" : "haute", "moyenne" ou "faible" ;
                "query" : 1 à 3 mots-clés de recherche en français pour trouver cette pièce ;
                "note" : une phrase courte en français sur ce qu'il faut vérifier (référence, côté, motorisation).
                Si la photo ne montre pas une pièce automobile, mets "part" à null.
                """.formatted(categories);
        Map<String, Object> body = Map.of(
                "model", model,
                "max_tokens", 400,
                "messages", List.of(Map.of("role", "user", "content", List.of(
                        Map.of("type", "image", "source", Map.of("type", "base64", "media_type", media,
                                "data", Base64.getEncoder().encodeToString(file.getBytes()))),
                        Map.of("type", "text", "text", prompt)))));
        HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.anthropic.com/v1/messages"))
                .timeout(Duration.ofSeconds(40))
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw ApiException.badRequest("Analyse interrompue, réessaie.");
        }
        if (response.statusCode() != 200) {
            log.warn("Analyse photo refusée par l'API : HTTP {}", response.statusCode());
            throw new ApiException(org.springframework.http.HttpStatus.BAD_GATEWAY, "Analyse indisponible, réessaie plus tard.");
        }
        JsonNode root = mapper.readTree(response.body());
        String text = root.path("content").path(0).path("text").asText("");
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new ApiException(org.springframework.http.HttpStatus.BAD_GATEWAY, "Pièce non reconnue, essaie une autre photo.");
        }
        JsonNode json = mapper.readTree(text.substring(start, end + 1));
        String part = textOrNull(json, "part");
        if (part == null) {
            throw ApiException.badRequest("Aucune pièce auto reconnue sur cette photo.");
        }
        String category = textOrNull(json, "category");
        if (category == null || Arrays.stream(Category.values()).noneMatch(c -> c.name().equals(json.path("category").asText()))) {
            category = Category.AUTRE.name();
        }
        String condition = textOrNull(json, "condition");
        if (condition == null || !List.of("NEUF", "TRES_BON", "BON", "POUR_PIECES").contains(condition)) {
            condition = "BON";
        }
        String query = textOrNull(json, "query");
        return new Identification(part, category, textOrNull(json, "make"), textOrNull(json, "model"), condition,
                textOrNull(json, "confidence"), query == null ? part : query, textOrNull(json, "note"));
    }

    private void checkRate(String key) {
        Instant now = Instant.now();
        Window w = usage.compute(key == null ? "?" : key, (k, old) ->
                old == null || old.start.isBefore(now.minus(Duration.ofHours(1))) ? new Window(now, 1) : new Window(old.start, old.count + 1));
        if (w.count > HOURLY_LIMIT) {
            throw ApiException.badRequest("Trop d'analyses, réessaie dans une heure.");
        }
        if (usage.size() > 5000) {
            usage.entrySet().removeIf(e -> e.getValue().start.isBefore(now.minus(Duration.ofHours(1))));
        }
    }

    private static String textOrNull(JsonNode json, String field) {
        JsonNode n = json.get(field);
        if (n == null || n.isNull()) {
            return null;
        }
        String s = n.asText().trim();
        return s.isEmpty() || "null".equalsIgnoreCase(s) ? null : s;
    }

    private record Window(Instant start, int count) {
    }
}
