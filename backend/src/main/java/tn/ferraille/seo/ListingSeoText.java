package tn.ferraille.seo;

import java.util.Locale;

/**
 * Titre et description d'une fiche de pièce pour les moteurs de recherche, pensés pour les recherches
 * du type « phare 208 occasion tunis ».
 */
public final class ListingSeoText {

    private static final String SITE_NAME = "Ferraille";

    private ListingSeoText() {
    }

    /**
     * Construit le titre d'une fiche.
     *
     * @param title titre saisi par le vendeur
     * @param make  marque du premier véhicule compatible, ou {@code null}
     * @param model modèle du premier véhicule compatible, ou {@code null}
     * @param city  ville de l'annonce, ou {@code null}
     * @param price prix déjà formaté
     * @return titre du type « Phare avant Peugeot 208 occasion Tunis | 180 DT | Ferraille »
     */
    public static String title(String title, String make, String model, String city, String price) {
        StringBuilder sb = new StringBuilder(capitalize(clean(title)));
        String car = missingCar(title, make, model);
        if (!car.isEmpty()) {
            sb.append(' ').append(car);
        }
        sb.append(" occasion");
        String place = clean(city);
        sb.append(' ').append(place.isEmpty() ? "Tunisie" : place);
        return sb.append(" | ").append(price).append(" | ").append(SITE_NAME).toString();
    }

    /**
     * Construit la description d'une fiche.
     *
     * @param title      titre saisi par le vendeur
     * @param city       ville de l'annonce, ou {@code null}
     * @param price      prix déjà formaté
     * @param negotiable vrai si le prix est négociable
     * @param condition  état de la pièce en toutes lettres
     * @param vehicles   véhicules compatibles en toutes lettres, éventuellement vide
     * @return description limitée à 160 caractères
     */
    public static String description(String title, String city, String price, boolean negotiable, String condition,
                                     String vehicles) {
        String place = clean(city);
        String text = capitalize(clean(title)) + " d'occasion à " + (place.isEmpty() ? "Tunisie" : place) + " : " + price
                + (negotiable && !price.startsWith("Prix") ? ", négociable" : "") + ". " + capitalize(clean(condition)) + ". "
                + (vehicles == null || vehicles.isBlank() ? "" : "Compatible " + vehicles + ". ")
                + "Contacte le vendeur sur WhatsApp, sans commission.";
        return text.length() <= 160 ? text : text.substring(0, 159).trim() + "…";
    }

    static String missingCar(String title, String make, String model) {
        String m = clean(model);
        if (m.isEmpty() || m.equalsIgnoreCase("Tous modèles")) {
            return "";
        }
        String haystack = " " + clean(title).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{Nd}]+", " ") + " ";
        String firstWord = java.util.Arrays.stream(m.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{Nd}]+"))
                .filter(w -> !w.isEmpty()).findFirst().orElse("");
        if (!firstWord.isEmpty() && haystack.contains(" " + firstWord + " ")) {
            return "";
        }
        String mk = clean(make);
        return (mk.isEmpty() || haystack.contains(" " + mk.toLowerCase(Locale.ROOT) + " ") ? m : mk + " " + m).trim();
    }

    private static String clean(String s) {
        return s == null ? "" : s.replaceAll("\\s+", " ").trim();
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }
}
