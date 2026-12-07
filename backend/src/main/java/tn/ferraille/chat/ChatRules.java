package tn.ferraille.chat;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Règles simples et sans état du tchat acheteur ↔ vendeur.
 */
public final class ChatRules {

    private static final SecureRandom RANDOM = new SecureRandom();

    private ChatRules() {
    }

    /**
     * Normalise un numéro tunisien saisi librement.
     *
     * @param raw numéro saisi
     * @return chiffres seuls, préfixés par 216 pour un numéro local à 8 chiffres, ou {@code null} si invalide
     */
    public static String phone(String raw) {
        if (raw == null) {
            return null;
        }
        String digits = raw.replaceAll("\\D", "");
        if (digits.startsWith("00")) {
            digits = digits.substring(2);
        }
        if (digits.length() == 8) {
            digits = "216" + digits;
        }
        return digits.length() >= 8 && digits.length() <= 15 ? digits : null;
    }

    /**
     * Nettoie le texte d'un message.
     *
     * @param raw texte saisi
     * @return texte sans espaces superflus, tronqué à 1000 caractères, ou {@code null} s'il est vide
     */
    public static String body(String raw) {
        if (raw == null) {
            return null;
        }
        String clean = raw.replaceAll("[\\t\\x0B\\f\\r]+", " ").replaceAll("\\n{3,}", "\n\n").trim();
        if (clean.isEmpty()) {
            return null;
        }
        return clean.length() > 1000 ? clean.substring(0, 1000) : clean;
    }

    /**
     * Génère un jeton d'accès secret à une discussion.
     *
     * @return jeton URL-safe de 32 caractères
     */
    public static String token() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
