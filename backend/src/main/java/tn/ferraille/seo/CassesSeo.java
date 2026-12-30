package tn.ferraille.seo;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import tn.ferraille.community.CommunityDtos.CasseCard;

/**
 * Titre et description des pages « Casses » pour les moteurs de recherche : chiffres concrets et villes, pour donner
 * envie de cliquer depuis Google.
 */
public final class CassesSeo {

    private CassesSeo() {
    }

    /**
     * Construit le titre de la page.
     *
     * @param city la ville, ou {@code null} pour toute la Tunisie
     * @param casses le nombre de casses affichées
     * @param pieces le nombre de pièces en ligne chez ces casses
     * @param siteName le nom du site
     * @return le titre
     */
    public static String title(String city, int casses, int pieces, String siteName) {
        String where = city == null ? "Tunisie" : city;
        if (casses == 0) {
            return "Casse auto " + where + " : pièces d'occasion | " + siteName;
        }
        String count = casses + " casse" + (casses > 1 ? "s" : "");
        if (city == null) {
            String parts = pieces > 0 ? ", " + pieces + " pièce" + (pieces > 1 ? "s" : "") : "";
            return "Casse auto Tunisie près de chez toi : " + count + parts + " | " + siteName;
        }
        String parts = pieces > 0 ? ", " + pieces + " pièce" + (pieces > 1 ? "s" : "") + " d'occasion" : "";
        return "Casse auto " + where + " : " + count + parts + " | " + siteName;
    }

    /**
     * Construit la description de la page.
     *
     * @param city la ville, ou {@code null} pour toute la Tunisie
     * @param cities les villes les plus représentées, citées quand la page couvre toute la Tunisie
     * @return la description
     */
    public static String description(String city, List<String> cities) {
        String start = city == null
                ? "Trouve une casse auto près de chez toi" + (cities.isEmpty() ? "" : " : " + String.join(", ", cities) + "…")
                : "Casses auto à " + city + " et pièces d'occasion disponibles près de chez toi";
        return start + " Moteurs, boîtes de vitesses, phares, carrosserie. Appelle la casse directement sur WhatsApp, sans commission.";
    }

    /**
     * Additionne les pièces en ligne des casses.
     *
     * @param cards les casses
     * @return le nombre total de pièces
     */
    public static int pieces(List<CasseCard> cards) {
        return cards.stream().mapToInt(c -> (int) c.listingsCount()).sum();
    }

    /**
     * Donne les villes qui comptent le plus de casses.
     *
     * @param cards les casses
     * @param limit le nombre de villes voulues
     * @return les villes, de la plus représentée à la moins représentée
     */
    public static List<String> topCities(List<CasseCard> cards, int limit) {
        Map<String, Long> counts = cards.stream().map(CasseCard::city).filter(Objects::nonNull).map(String::trim)
                .filter(c -> !c.isEmpty() && c.length() <= 20)
                .collect(Collectors.groupingBy(c -> Character.toUpperCase(c.charAt(0)) + c.substring(1).toLowerCase(), Collectors.counting()));
        return counts.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(limit)
                .map(Map.Entry::getKey).toList();
    }

    /**
     * Construit le paragraphe d'introduction de la page, avec les mots que les gens tapent sur Google.
     *
     * @param city la ville, ou {@code null} pour toute la Tunisie
     * @param casses le nombre de casses affichées
     * @param pieces le nombre de pièces en ligne chez ces casses
     * @return le paragraphe, en texte brut
     */
    public static String intro(String city, int casses, int pieces) {
        String where = city == null ? "en Tunisie" : "à " + city;
        String count = casses == 0 ? "les casses auto" : casses + " casse" + (casses > 1 ? "s" : "") + " auto et ferrailleur" + (casses > 1 ? "s" : "");
        String stock = pieces > 0 ? ", avec " + pieces + " pièce" + (pieces > 1 ? "s" : "") + " détachée" + (pieces > 1 ? "s" : "") + " d'occasion en ligne" : "";
        return "Tu cherches une casse auto " + where + " ? Retrouve sur Ferraille " + count + (casses == 0 ? "" : " " + where) + stock
                + " : moteurs, boîtes de vitesses, phares, portières, pare-chocs, jantes, calculateurs. "
                + "Appelle la casse directement sur WhatsApp ou par téléphone, sans intermédiaire et sans commission. "
                + "Pièce introuvable ? Publie une demande gratuite : les casses qui l'ont te contactent."
                + (city == null ? " Pour trouver une casse auto autour de toi, choisis ta ville : Tunis, Sfax, Sousse, Bizerte, Nabeul, Monastir…" : "");
    }
}
