package tn.ferraille.listing;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sépare le prix que certains vendeurs écrivent dans le titre de l'annonce, par exemple
 * « 2 feu avant golf 4 prix 350 dt », pour garder un titre propre et remplir le prix.
 */
public final class TitlePrice {

    private static final String AMOUNT = "(\\d{1,3}(?:[.,\\s]\\d{3})+|\\d+)";
    private static final String CURRENCY = "(?:dt|dnt|tnd|dinars?|د\\.?\\s?ت|دينار|ألف|الف)";
    private static final Pattern WITH_CURRENCY = Pattern.compile(
            "[\\s,;:–-]*(?:(?:prix|السوم|سوم|price)\\s*:?\\s*(?:de\\s*)?)?" + AMOUNT + "\\s*" + CURRENCY + "(?![\\p{L}])[\\s,;.!]*",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern WITH_WORD = Pattern.compile(
            "[\\s,;:–-]*(?:prix|السوم|سوم|price)\\s*:?\\s*" + AMOUNT + "(?![\\p{L}\\d])[\\s,;.!]*",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private TitlePrice() {
    }

    /**
     * Titre nettoyé et prix trouvé dans le titre.
     *
     * @param title le titre sans le prix
     * @param price le prix trouvé, ou {@code null}
     */
    public record Result(String title, BigDecimal price) {
    }

    /**
     * Retire le prix écrit dans un titre.
     *
     * @param raw le titre saisi par le vendeur
     * @return le titre sans le prix et le prix trouvé ; le titre d'origine si le retirer le viderait
     */
    public static Result split(String raw) {
        String title = raw == null ? "" : raw.trim();
        Matcher m = WITH_CURRENCY.matcher(title);
        if (!m.find()) {
            m = WITH_WORD.matcher(title);
            if (!m.find()) {
                return new Result(title, null);
            }
        }
        BigDecimal price = amount(m.group(1));
        String cleaned = (title.substring(0, m.start()) + " " + title.substring(m.end())).replaceAll("\\s+", " ").trim();
        if (cleaned.length() < 3 || price == null) {
            return new Result(title, null);
        }
        return new Result(cleaned, price);
    }

    private static BigDecimal amount(String raw) {
        String digits = raw.replaceAll("[.,\\s](\\d{3})", "$1");
        try {
            BigDecimal value = new BigDecimal(digits);
            return value.compareTo(BigDecimal.valueOf(5)) < 0 || value.compareTo(BigDecimal.valueOf(999_999)) > 0 ? null : value;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
