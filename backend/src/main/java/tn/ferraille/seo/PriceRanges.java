package tn.ferraille.seo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import tn.ferraille.listing.Category;

/**
 * Fourchettes de prix des pièces d'occasion par catégorie, calculées à partir des annonces en ligne.
 */
public final class PriceRanges {

    private PriceRanges() {
    }

    /**
     * Fourchette de prix d'une catégorie.
     *
     * @param category la catégorie
     * @param min      le prix le plus bas
     * @param max      le prix le plus haut
     * @param count    le nombre d'annonces avec un prix
     */
    public record Range(Category category, BigDecimal min, BigDecimal max, int count) {
    }

    /**
     * Calcule les fourchettes de prix, des catégories les plus représentées aux moins représentées.
     *
     * @param prices les couples catégorie et prix des annonces ; les prix absents ou nuls sont ignorés
     * @return une fourchette par catégorie qui a au moins une annonce avec un prix
     */
    public static List<Range> of(List<Map.Entry<Category, BigDecimal>> prices) {
        Map<Category, List<BigDecimal>> byCategory = new EnumMap<>(Category.class);
        for (Map.Entry<Category, BigDecimal> e : prices) {
            if (e.getKey() != null && e.getValue() != null && e.getValue().signum() > 0) {
                byCategory.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue());
            }
        }
        List<Range> ranges = new ArrayList<>();
        byCategory.forEach((c, list) -> ranges.add(new Range(c,
                list.stream().min(BigDecimal::compareTo).orElseThrow(),
                list.stream().max(BigDecimal::compareTo).orElseThrow(), list.size())));
        ranges.sort((a, b) -> b.count() != a.count() ? Integer.compare(b.count(), a.count()) : a.category().compareTo(b.category()));
        return ranges;
    }

    /**
     * Texte d'une fourchette, par exemple « de 120 à 450 DT » ou « 300 DT ».
     *
     * @param r la fourchette
     * @return le texte
     */
    public static String text(Range r) {
        String min = r.min().stripTrailingZeros().toPlainString();
        String max = r.max().stripTrailingZeros().toPlainString();
        return min.equals(max) ? min + " DT" : "de " + min + " à " + max + " DT";
    }

    /**
     * @param ranges les fourchettes
     * @return le prix le plus bas toutes catégories confondues, ou {@code null}
     */
    public static BigDecimal lowest(List<Range> ranges) {
        return ranges.stream().map(Range::min).min(BigDecimal::compareTo).orElse(null);
    }
}
