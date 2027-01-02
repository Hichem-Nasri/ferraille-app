package tn.ferraille.commande;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Set;

/**
 * Règles des commandes de pièces : modes de remise, statuts et textes envoyés sur WhatsApp.
 */
public final class OrderRules {

    /** Le vendeur livre la pièce. */
    public static final String DELIVERY = "LIVRAISON";
    /** Le vendeur met la pièce dans un louage vers la ville de l'acheteur. */
    public static final String LOUAGE = "LOUAGE";
    /** L'acheteur vient chercher la pièce chez le vendeur. */
    public static final String PICKUP = "RETRAIT";

    public static final Set<String> MODES = Set.of(DELIVERY, LOUAGE, PICKUP);

    private static final SecureRandom RANDOM = new SecureRandom();

    private OrderRules() {
    }

    /**
     * Valide le mode de remise choisi.
     *
     * @param mode le mode saisi
     * @return le mode en majuscules, ou {@code null} s'il est inconnu
     */
    public static String mode(String mode) {
        String clean = mode == null ? "" : mode.trim().toUpperCase(java.util.Locale.ROOT);
        return MODES.contains(clean) ? clean : null;
    }

    /**
     * Décrit le mode de remise en dialecte tunisien, pour les messages WhatsApp.
     *
     * @param mode le mode
     * @return la description
     */
    public static String modeArabic(String mode) {
        return switch (mode == null ? "" : mode) {
            case DELIVERY -> "توصيل للدار";
            case LOUAGE -> "تتبعث في لواج";
            case PICKUP -> "يجي ياخذها بنفسو";
            default -> "نتفاهمو في التلفون";
        };
    }

    /**
     * Nettoie un texte libre sur une ligne.
     *
     * @param raw le texte saisi
     * @param max la longueur maximale
     * @return le texte nettoyé, ou {@code null} s'il est vide
     */
    public static String text(String raw, int max) {
        if (raw == null) {
            return null;
        }
        String clean = raw.replaceAll("\\s+", " ").trim();
        if (clean.isEmpty()) {
            return null;
        }
        return clean.length() > max ? clean.substring(0, max) : clean;
    }

    /**
     * Garde le prénom d'un nom complet.
     *
     * @param name le nom saisi
     * @return le premier mot
     */
    public static String firstName(String name) {
        String clean = text(name, 80);
        return clean == null ? "" : clean.split(" ")[0];
    }

    static String token() {
        byte[] bytes = new byte[12];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
