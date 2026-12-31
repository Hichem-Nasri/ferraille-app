package tn.ferraille.seo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Estime la date de première immatriculation d'une voiture tunisienne à partir de la série de sa plaque
 * (le nombre à gauche de « تونس »). Les séries montent d'une unité tous les 9 999 véhicules ; la date est
 * interpolée entre des repères publics.
 */
public final class PlateYears {

    /**
     * Estimation pour une série.
     *
     * @param series    série demandée
     * @param year      année estimée, ou {@code null} hors de la plage connue
     * @param month     mois estimé (1 à 12), ou {@code null}
     * @param precise   vrai quand l'estimation est fiable à quelques mois près, faux à un an près
     * @param label     phrase prête à afficher
     */
    public record Estimate(int series, Integer year, Integer month, boolean precise, String label) {
    }

    /**
     * Plage de séries d'une année.
     *
     * @param year année
     * @param from première série de l'année
     * @param to   dernière série de l'année
     */
    public record YearRange(int year, int from, int to) {
    }

    public static final int FIRST = 100;
    public static final int LAST = 262;
    private static final int PRECISE_FROM = 194;

    private static final double[][] ANCHORS = {
            {100, 2001.55}, {131, 2008.0}, {136, 2009.0}, {140, 2009.95}, {159, 2011.5}, {161, 2013.0},
            {165, 2013.9}, {168, 2014.0}, {176, 2014.95}, {178, 2015.5}, {191, 2016.5}, {194, 2017.0},
            {200, 2017.75}, {203, 2018.0}, {208, 2018.95}, {209, 2019.0}, {214, 2019.95}, {215, 2020.0},
            {220, 2020.95}, {221, 2021.0}, {227, 2021.95}, {234, 2022.95}, {241, 2023.95}, {248, 2024.95},
            {253, 2025.5}, {258, 2026.0}, {261, 2026.8}, {262, 2026.98}
    };

    private static final String[] MONTHS = {"janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août",
            "septembre", "octobre", "novembre", "décembre"};

    private PlateYears() {
    }

    /**
     * Lit la série dans ce que l'utilisateur a tapé : la série seule ou la plaque complète.
     *
     * @param text saisie, par exemple « 245 », « 245 TU 1234 » ou « 245 تونس 1234 »
     * @return la série, ou {@code null} si aucun nombre de 2 ou 3 chiffres n'est trouvé
     */
    public static Integer parse(String text) {
        if (text == null) {
            return null;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{2,3})(?!\\d)").matcher(text.trim());
        return m.find() ? Integer.valueOf(m.group(1)) : null;
    }

    /**
     * Estime la date d'immatriculation d'une série.
     *
     * @param series série de la plaque
     * @return l'estimation
     */
    public static Estimate estimate(int series) {
        if (series < FIRST) {
            return new Estimate(series, null, null, false, "Série " + series + " : voiture immatriculée avant 2001");
        }
        if (series > LAST) {
            return new Estimate(series, 2026, null, false, "Série " + series + " : voiture très récente, immatriculée fin 2026 ou après");
        }
        double when = when(series);
        int year = (int) Math.floor(when);
        int month = Math.min(12, (int) Math.floor((when - year) * 12) + 1);
        boolean precise = series >= PRECISE_FROM;
        String label = precise
                ? "Série " + series + " : voiture immatriculée vers " + MONTHS[month - 1] + " " + year
                : "Série " + series + " : voiture immatriculée vers " + year + " (à un an près)";
        return new Estimate(series, year, precise ? month : null, precise, label);
    }

    /**
     * Donne, pour chaque année, la plage de séries correspondante.
     *
     * @return les années de la plus récente à la plus ancienne
     */
    public static List<YearRange> table() {
        Map<Integer, int[]> byYear = new LinkedHashMap<>();
        for (int s = FIRST; s <= LAST; s++) {
            int y = (int) Math.floor(when(s));
            int[] range = byYear.computeIfAbsent(y, k -> new int[]{Integer.MAX_VALUE, Integer.MIN_VALUE});
            range[0] = Math.min(range[0], s);
            range[1] = Math.max(range[1], s);
        }
        List<YearRange> rows = new ArrayList<>();
        byYear.forEach((y, r) -> rows.add(new YearRange(y, r[0], r[1])));
        rows.sort((a, b) -> Integer.compare(b.year(), a.year()));
        return rows;
    }

    static double when(int series) {
        for (int i = 1; i < ANCHORS.length; i++) {
            double s1 = ANCHORS[i][0];
            if (series <= s1) {
                double s0 = ANCHORS[i - 1][0];
                double t0 = ANCHORS[i - 1][1];
                double t1 = ANCHORS[i][1];
                return t0 + (series - s0) / (s1 - s0) * (t1 - t0);
            }
        }
        return ANCHORS[ANCHORS.length - 1][1];
    }
}
