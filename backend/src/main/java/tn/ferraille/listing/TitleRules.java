package tn.ferraille.listing;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Corrections sûres des titres d'annonces : fautes courantes, majuscules, et voiture ajoutée à un titre qui ne
 * contient que le nom de la pièce.
 */
public final class TitleRules {

    private static final int MAX = 120;
    private static final Map<Pattern, String> WORDS = new LinkedHashMap<>();
    private static final Set<String> GENERIC = Set.of("moteur", "demarreur", "alternateur", "amortisseur", "amortisseurs",
            "radiateur", "phare", "phares", "feu", "feux", "retroviseur", "portiere", "porte", "capot", "calandre",
            "pare-chocs", "boite de vitesses", "embrayage", "kit embrayage", "injecteur", "injecteurs", "volant",
            "airbag", "compresseur", "compresseur clim", "tableau de bord", "piece", "pieces", "jante", "jantes",
            "pompe", "turbo", "culasse", "faisceau", "calculateur", "uch", "aile", "malle", "siege", "sieges", "salon",
            "pompe a injection", "pompe a essence", "bobine", "vanne egr", "collecteur", "cardan", "cremaillere");
    private static final Set<String> KEEP_UPPER = Set.of("bmw", "vw", "dci", "hdi", "tdi", "cdi", "gti", "abs", "egr",
            "uch", "esp", "gpl", "led", "xenon", "kia", "mg", "byd", "ds", "ac", "ii", "iii", "hb20");

    static {
        word("mou?teure?s?|motor|moteure", "Moteur");
        word("d[eé]mm?arr?eure?|demareur|demmareur", "Démarreur");
        word("alternateure|alternatuer|altirnateur|alternatur", "Alternateur");
        word("amm?orr?t[iy]ss?eure?", "Amortisseur");
        word("radiateure|radiatur|radiatore", "Radiateur");
        word("pare ?-?chocs?|parchocs?|parechocs?|barchoc|barchocs", "Pare-chocs");
        word("r[eé]troviseure?|retrovisseur|retroviseur", "Rétroviseur");
        word("embr[iy]a?y?ge|embriyage|embreillage|embrayge", "Embrayage");
        word("injecteure|injectur", "Injecteur");
        word("compress?eure?|compreseur", "Compresseur");
        word("calculateure|calculatur", "Calculateur");
        word("volan|voulant", "Volant");
        word("c[uû]lass?e", "Culasse");
        word("bo[iî]te (a |à )?vitess?es?", "Boîte de vitesses");
        word("tabl[eo]au de bore?d?", "Tableau de bord");
        word("porti[eè]re", "Portière");
        word("arri[eè]re", "arrière");
        word("pi[eè]ces", "pièces");
        word("pi[eè]ce", "pièce");
    }

    private TitleRules() {
    }

    private static void word(String regex, String replacement) {
        WORDS.put(Pattern.compile("(?iu)(?<![\\p{L}\\d])(" + regex + ")(?![\\p{L}\\d])"), replacement);
    }

    /**
     * Corrige un titre.
     *
     * @param title titre saisi par le vendeur
     * @param make  marque de la première compatibilité, ou {@code null}
     * @param model modèle de la première compatibilité, ou {@code null}
     * @return le titre corrigé, identique à l'entrée s'il n'y a rien de sûr à corriger
     */
    public static String clean(String title, String make, String model) {
        if (title == null || title.isBlank()) {
            return title;
        }
        String t = title.trim().replaceAll("\\s+", " ");
        if (t.matches(".*\\p{InArabic}.*")) {
            return t;
        }
        if (isShouting(t)) {
            t = lowerKeepingAcronyms(t);
        }
        for (Map.Entry<Pattern, String> e : WORDS.entrySet()) {
            Matcher m = e.getKey().matcher(t);
            t = m.replaceAll(Matcher.quoteReplacement(e.getValue()));
        }
        t = t.replaceAll("(?i)\\byamaha(\\d+)", "Yamaha $1");
        t = Character.toUpperCase(t.charAt(0)) + t.substring(1);
        if (isGeneric(t) && usable(make)) {
            String car = make.trim() + (usable(model) ? " " + model.trim() : "");
            if (!fold(t).contains(fold(make))) {
                t = t + " " + car;
            }
        }
        return t.length() > MAX ? t.substring(0, MAX).trim() : t;
    }

    /**
     * Forme de comparaison d'un titre pour repérer les doublons.
     *
     * @param title titre
     * @return titre sans accents, casse ni ponctuation
     */
    public static String key(String title) {
        return title == null ? "" : fold(title).replaceAll("[^a-z0-9\\p{InArabic}]+", " ").trim();
    }

    static boolean isGeneric(String title) {
        return GENERIC.contains(fold(title).replaceAll("[^a-z -]", "").trim());
    }

    private static boolean usable(String value) {
        return value != null && !value.isBlank() && !value.equalsIgnoreCase("autre") && !value.equals("-");
    }

    private static boolean isShouting(String t) {
        long letters = t.chars().filter(Character::isLetter).count();
        long upper = t.chars().filter(Character::isUpperCase).count();
        return letters >= 5 && upper * 10 >= letters * 8;
    }

    private static String lowerKeepingAcronyms(String t) {
        StringBuilder out = new StringBuilder();
        for (String w : t.split(" ")) {
            String l = w.toLowerCase(Locale.ROOT);
            String core = l.replaceAll("[^a-z0-9]", "");
            out.append(out.isEmpty() ? "" : " ").append(KEEP_UPPER.contains(core) || core.matches(".*\\d.*") ? w : l);
        }
        return out.toString();
    }

    private static String fold(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
