package tn.ferraille.seo;

import java.math.BigDecimal;
import java.util.List;

/**
 * Lignes du catalogue de produits Meta (Facebook et Instagram) au format CSV.
 */
public final class MetaCatalog {

    /** En-tête du fichier, dans l'ordre attendu des colonnes. */
    public static final String HEADER =
            "id,title,description,availability,condition,price,link,image_link,additional_image_link,brand,google_product_category";

    /** En-tête du flux Google Merchant Center : les colonnes Meta suivies de l'absence d'identifiant produit. */
    public static final String GOOGLE_HEADER = HEADER + ",identifier_exists";

    private static final String CATEGORY = "5613";

    /**
     * Pièce à publier dans le catalogue.
     *
     * @param id          l'identifiant de l'annonce
     * @param title       le titre
     * @param description la description, éventuellement vide
     * @param price       le prix en dinars
     * @param link        l'adresse complète de l'annonce
     * @param images      les adresses complètes des photos, la première étant la principale
     * @param brand       la marque du véhicule, éventuellement absente
     * @param city        la ville du vendeur, éventuellement absente
     */
    public record Item(long id, String title, String description, BigDecimal price, String link, List<String> images,
                       String brand, String city) {
    }

    private MetaCatalog() {
    }

    /**
     * Indique si une annonce peut entrer dans le catalogue : Meta exige un prix et une photo.
     *
     * @param price  le prix
     * @param photos le nombre de photos
     * @return {@code true} si l'annonce est publiable
     */
    public static boolean realSeller(boolean admin, String email) {
        return !admin && (email == null || !email.toLowerCase().endsWith("@demo.ferraille.tn"));
    }

    public static boolean eligible(BigDecimal price, int photos) {
        return price != null && price.signum() > 0 && photos > 0;
    }

    /**
     * Construit la ligne CSV d'une pièce.
     *
     * @param item la pièce
     * @return la ligne, sans retour à la ligne final
     */
    public static String row(Item item) {
        String title = cut(clean(item.title()), 150);
        String place = item.city() == null || item.city().isBlank() ? "" : " · " + clean(item.city());
        String description = clean(item.description());
        if (description.isEmpty()) {
            description = title;
        }
        description = cut(description + place + " · Contactez le vendeur directement sur Ferraille", 5000);
        String price = item.price().setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() + " TND";
        String extra = String.join(",", item.images().stream().skip(1).limit(9).toList());
        String brand = item.brand() == null || item.brand().isBlank() ? "Ferraille" : clean(item.brand());
        return String.join(",", csv(String.valueOf(item.id())), csv(title), csv(description), "in stock", "used",
                csv(price), csv(item.link()), csv(item.images().get(0)), csv(extra), csv(brand), CATEGORY);
    }

    /**
     * Construit la ligne d'une pièce pour Google Merchant Center : une pièce d'occasion n'a ni code-barres ni référence fabricant.
     *
     * @param item la pièce
     * @return la ligne, sans retour à la ligne final
     */
    public static String googleRow(Item item) {
        return row(new Item(item.id(), googleTitle(item.title()), item.description(), item.price(), item.link(),
                item.images(), item.brand(), item.city())) + ",no";
    }

    /**
     * Précise dans le titre qu'il s'agit d'une pièce, pour que Google ne prenne pas l'annonce pour un véhicule à vendre.
     *
     * @param title le titre de l'annonce
     * @return le titre suivi de « - pièce d'occasion » s'il ne parle pas déjà de pièce
     */
    public static String googleTitle(String title) {
        String result = clean(title);
        String lower = java.text.Normalizer.normalize(result, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT);
        return lower.contains("piece") ? result : result + " - pièce d'occasion";
    }

    /**
     * Complète le titre d'une annonce avec la marque et le modèle quand ils n'y figurent pas déjà.
     *
     * @param title le titre saisi par le vendeur
     * @param make  la marque, éventuellement absente
     * @param model le modèle, éventuellement absent
     * @return un titre du type « Démarreur BMW Série 3 »
     */
    public static String title(String title, String make, String model) {
        String result = clean(title);
        String lower = result.toLowerCase(java.util.Locale.ROOT);
        for (String part : new String[] {make, model}) {
            if (part != null && !part.isBlank() && !part.equals("..") && !lower.contains(part.toLowerCase(java.util.Locale.ROOT))) {
                result = result + " " + clean(part);
                lower = result.toLowerCase(java.util.Locale.ROOT);
            }
        }
        return result;
    }

    private static String clean(String s) {
        return s == null ? "" : s.replaceAll("\\s+", " ").trim();
    }

    private static String cut(String s, int max) {
        return s.length() > max ? s.substring(0, max - 1) + "…" : s;
    }

    private static String csv(String s) {
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
