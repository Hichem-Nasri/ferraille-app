package tn.ferraille.analytics;

import java.util.Locale;
import java.util.Set;

/**
 * Nettoie les mesures de lenteur envoyées par les navigateurs pour ne garder qu'une forme anonyme et bornée.
 */
public final class SlowInteractionRules {

    private static final Set<String> EVENTS = Set.of("click", "pointerdown", "pointerup", "keydown", "keyup", "input",
            "change", "touchstart", "touchend", "mousedown", "mouseup");

    private SlowInteractionRules() {
    }

    /**
     * Réduit un chemin de page à sa forme générique, sans identifiant ni jeton.
     *
     * @param path chemin envoyé par le navigateur
     * @return chemin générique, par exemple {@code /piece/:id}
     */
    public static String cleanPath(String path) {
        if (path == null || !path.startsWith("/")) {
            return "/";
        }
        String noQuery = path.split("[?#]", 2)[0];
        String[] parts = noQuery.split("/");
        StringBuilder out = new StringBuilder();
        for (int i = 1; i < parts.length && i <= 3; i++) {
            String part = parts[i];
            if (part.isEmpty()) {
                continue;
            }
            boolean generic = part.matches("\\d+") || part.length() > 24 || i >= 2 && parts[1].matches("piece|casse|vendeur|ma-demande|r|c");
            out.append('/').append(generic ? ":id" : part.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9-]", ""));
        }
        String result = out.isEmpty() ? "/" : out.toString();
        return result.length() > 120 ? result.substring(0, 120) : result;
    }

    /**
     * Garde du descripteur d'élément seulement les lettres, chiffres et séparateurs CSS.
     *
     * @param target descripteur envoyé par le navigateur
     * @return descripteur borné à 120 caractères
     */
    public static String cleanTarget(String target) {
        if (target == null || target.isBlank()) {
            return "?";
        }
        String clean = target.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._#> -]", "").trim();
        if (clean.isEmpty()) {
            return "?";
        }
        return clean.length() > 120 ? clean.substring(0, 120) : clean;
    }

    /**
     * Accepte seulement les types d'événements connus.
     *
     * @param event type d'événement
     * @return type d'événement reconnu, ou {@code autre}
     */
    public static String cleanEvent(String event) {
        String e = event == null ? "" : event.toLowerCase(Locale.ROOT);
        return EVENTS.contains(e) ? e : "autre";
    }

    /**
     * Borne la durée mesurée.
     *
     * @param ms durée en millisecondes
     * @return durée entre 0 et 10 000 ms
     */
    public static int cleanDuration(int ms) {
        return Math.max(0, Math.min(ms, 10_000));
    }

    /**
     * Déduit le type d'appareil du navigateur.
     *
     * @param userAgent en-tête User-Agent
     * @return {@code mobile} ou {@code ordinateur}
     */
    public static String device(String userAgent) {
        return userAgent != null && userAgent.contains("Mobi") ? "mobile" : "ordinateur";
    }
}
