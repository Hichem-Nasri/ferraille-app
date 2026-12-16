package tn.ferraille.whatsapp;

import java.util.Optional;

/**
 * Réponse d'un vendeur par un bouton rapide du message WhatsApp « nouvelle demande ».
 *
 * @param available {@code true} si le vendeur a la pièce
 * @param token     le jeton de l'envoi de la demande à ce vendeur
 */
public record ButtonReply(boolean available, String token) {

    private static final String YES = "oui:";
    private static final String NO = "non:";

    /**
     * Charge utile du bouton « j'ai la pièce ».
     *
     * @param token le jeton de l'envoi
     * @return la valeur renvoyée par WhatsApp quand le vendeur appuie sur le bouton
     */
    public static String yes(String token) {
        return YES + token;
    }

    /**
     * Charge utile du bouton « je ne l'ai pas ».
     *
     * @param token le jeton de l'envoi
     * @return la valeur renvoyée par WhatsApp quand le vendeur appuie sur le bouton
     */
    public static String no(String token) {
        return NO + token;
    }

    /**
     * Lit la charge utile d'un bouton reçue par le webhook.
     *
     * @param payload la charge utile, éventuellement absente
     * @return la réponse du vendeur, ou vide si ce n'est pas un bouton de demande
     */
    public static Optional<ButtonReply> parse(String payload) {
        if (payload == null) {
            return Optional.empty();
        }
        String value = payload.trim();
        boolean yes = value.startsWith(YES);
        if (!yes && !value.startsWith(NO)) {
            return Optional.empty();
        }
        String token = value.substring(YES.length());
        if (!token.matches("[A-Za-z0-9_-]{16,40}")) {
            return Optional.empty();
        }
        return Optional.of(new ButtonReply(yes, token));
    }
}
