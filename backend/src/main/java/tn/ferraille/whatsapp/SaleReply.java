package tn.ferraille.whatsapp;

import java.util.Optional;

/**
 * Réponse d'un vendeur par un bouton rapide du message WhatsApp « confirmation de vente ».
 *
 * @param sold  {@code true} si le vendeur confirme que la pièce est vendue
 * @param token le jeton de la demande de confirmation
 */
public record SaleReply(boolean sold, String token) {

    private static final String YES = "vente:oui:";
    private static final String NO = "vente:non:";

    /**
     * Charge utile du bouton « vendue ».
     *
     * @param token le jeton de la confirmation
     * @return la valeur renvoyée par WhatsApp
     */
    public static String yes(String token) {
        return YES + token;
    }

    /**
     * Charge utile du bouton « toujours disponible ».
     *
     * @param token le jeton de la confirmation
     * @return la valeur renvoyée par WhatsApp
     */
    public static String no(String token) {
        return NO + token;
    }

    /**
     * Lit la charge utile d'un bouton reçue par le webhook.
     *
     * @param payload la charge utile, éventuellement absente
     * @return la réponse du vendeur, ou vide si ce n'est pas un bouton de confirmation de vente
     */
    public static Optional<SaleReply> parse(String payload) {
        if (payload == null) {
            return Optional.empty();
        }
        String value = payload.trim();
        boolean yes = value.startsWith(YES);
        if (!yes && !value.startsWith(NO)) {
            return Optional.empty();
        }
        String token = value.substring(YES.length());
        if (!token.matches("[a-z0-9]{16,40}")) {
            return Optional.empty();
        }
        return Optional.of(new SaleReply(yes, token));
    }
}
