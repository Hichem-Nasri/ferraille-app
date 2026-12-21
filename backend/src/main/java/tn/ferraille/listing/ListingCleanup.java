package tn.ferraille.listing;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * Nettoie ce que les vendeurs saisissent : numéros de téléphone écrits dans le titre ou la description (ils sont déjà
 * affichés dans le bloc contact) et prix de remplissage comme 1111 ou 111111 DT.
 */
public final class ListingCleanup {

    private static final Pattern PHONE = Pattern.compile(
            "(?iu)(?:(?:\\b(?:t[ée]l(?:[ée]phone)?|num(?:[ée]ro)?|whats?app|whtsapp|wtsp|watsap)\\b|واتساب|تلفون|نومرو)\\s*[:.\\-]?\\s*){0,3}"
                    + "(?:(?:\\+|00)\\s*216[\\s.\\-]*)?(?<![\\d\\p{L}])"
                    + "[2-9]\\d(?:\\d{6}|[\\s.\\-]\\d{3}[\\s.\\-]\\d{3}|(?:[\\s.\\-]\\d{2}){3})(?![\\d\\p{L}])");
    private static final Pattern SPACES = Pattern.compile("[\\s]{2,}");
    private static final Pattern DANGLING = Pattern.compile("(?:^[\\s,;:\\-–]+|[\\s,;:\\-–]+$)");

    private ListingCleanup() {
    }

    /**
     * Retire les numéros de téléphone tunisiens d'un texte.
     *
     * @param text le titre ou la description
     * @return le texte sans numéro, ou le texte d'origine si le retrait le viderait
     */
    public static String withoutPhones(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        String cleaned = PHONE.matcher(text).replaceAll(" ");
        cleaned = DANGLING.matcher(SPACES.matcher(cleaned).replaceAll(" ").trim()).replaceAll("");
        return cleaned.length() < 3 ? text.trim() : cleaned;
    }

    /**
     * Indique si un prix est un prix de remplissage : au moins 4 chiffres tous identiques, comme 1111 ou 99999.
     *
     * @param price le prix saisi
     * @return vrai si le prix doit être traité comme « Prix à discuter »
     */
    public static boolean isPlaceholderPrice(BigDecimal price) {
        if (price == null || price.signum() <= 0) {
            return false;
        }
        BigDecimal whole = price.stripTrailingZeros();
        if (whole.scale() > 0) {
            return false;
        }
        String digits = whole.toPlainString();
        return digits.length() >= 4 && digits.chars().distinct().count() == 1;
    }
}
