package tn.ferraille.whatsapp;

import java.util.Optional;

/**
 * Réponse d'un acheteur par un bouton rapide du message WhatsApp de suivi « لقيت القطعة ؟ ».
 *
 * @param outcome ce que l'acheteur répond
 * @param token   le jeton personnel de sa demande
 */
public record PurchaseReply(Outcome outcome, String token) {

    private static final String PREFIX = "achat:";

    /**
     * Les trois réponses possibles de l'acheteur.
     */
    public enum Outcome {
        /** Il a acheté la pièce chez un vendeur Ferraille. */
        FERRAILLE,
        /** Il l'a trouvée ailleurs. */
        AILLEURS,
        /** Il cherche encore. */
        CHERCHE
    }

    /**
     * Charge utile d'un bouton du message de suivi.
     *
     * @param outcome la réponse portée par le bouton
     * @param token   le jeton de la demande
     * @return la valeur renvoyée par WhatsApp quand l'acheteur appuie sur le bouton
     */
    public static String payload(Outcome outcome, String token) {
        return PREFIX + outcome.name().toLowerCase() + ":" + token;
    }

    /**
     * Lit la charge utile d'un bouton reçue par le webhook.
     *
     * @param payload la charge utile, éventuellement absente
     * @return la réponse de l'acheteur, ou vide si ce n'est pas un bouton de suivi d'achat
     */
    public static Optional<PurchaseReply> parse(String payload) {
        if (payload == null || !payload.trim().startsWith(PREFIX)) {
            return Optional.empty();
        }
        String[] parts = payload.trim().substring(PREFIX.length()).split(":", 2);
        if (parts.length != 2 || !parts[1].matches("[A-Za-z0-9_-]{16,40}")) {
            return Optional.empty();
        }
        for (Outcome outcome : Outcome.values()) {
            if (outcome.name().equalsIgnoreCase(parts[0])) {
                return Optional.of(new PurchaseReply(outcome, parts[1]));
            }
        }
        return Optional.empty();
    }
}
