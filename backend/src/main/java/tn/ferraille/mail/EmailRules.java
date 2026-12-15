package tn.ferraille.mail;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Règles d'envoi des emails de notification : adresses acceptées et limites anti-spam.
 */
public final class EmailRules {

    /**
     * Nombre maximum d'emails envoyés à un même utilisateur sur 24 heures.
     */
    public static final int MAX_PER_DAY = 10;

    /**
     * Délai pendant lequel on n'envoie pas deux fois un email pour la même page.
     */
    public static final int SAME_LINK_HOURS = 6;

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[A-Za-z]{2,}$");

    private EmailRules() {
    }

    /**
     * Indique si une adresse peut recevoir des notifications.
     *
     * @param email adresse à vérifier
     * @return vrai pour une vraie adresse, faux pour une adresse vide, invalide ou de démonstration
     */
    public static boolean deliverable(String email) {
        if (email == null || !EMAIL.matcher(email.trim()).matches()) {
            return false;
        }
        String lower = email.trim().toLowerCase(Locale.ROOT);
        return !lower.endsWith("@demo.ferraille.tn") && !lower.endsWith(".local") && !lower.endsWith("@example.com");
    }

    /**
     * Indique si un email peut partir compte tenu des envois récents.
     *
     * @param sameLinkRecently vrai si un email pour la même page est parti il y a moins de {@link #SAME_LINK_HOURS} heures
     * @param sentToday        nombre d'emails envoyés à l'utilisateur sur les dernières 24 heures
     * @return vrai si l'email peut être envoyé
     */
    public static boolean canSend(boolean sameLinkRecently, int sentToday) {
        return !sameLinkRecently && sentToday < MAX_PER_DAY;
    }
}
