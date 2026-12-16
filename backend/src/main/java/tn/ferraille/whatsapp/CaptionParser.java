package tn.ferraille.whatsapp;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tn.ferraille.listing.Category;

/**
 * Lit un texte libre envoyé sur WhatsApp (« Clio 3 phare avant 80 DT ») pour en tirer
 * le véhicule, l'année, le prix, la pièce et sa catégorie.
 */
public final class CaptionParser {

    /**
     * Véhicule connu du site.
     *
     * @param make  la marque
     * @param model le modèle
     */
    public record Vehicle(String make, String model) {
    }

    /**
     * Résultat de la lecture.
     *
     * @param make     la marque reconnue, ou {@code null}
     * @param model    le modèle reconnu, ou {@code null}
     * @param year     l'année, ou {@code null}
     * @param price    le prix en dinars, ou {@code null}
     * @param part     le nom de la pièce, ou {@code null}
     * @param category la catégorie devinée
     */
    public record Parsed(String make, String model, Integer year, BigDecimal price, String part, Category category) {

        /**
         * @return {@code true} si la marque et le modèle sont connus
         */
        public boolean hasVehicle() {
            return make != null && model != null;
        }
    }

    private static final List<String> MAKES = List.of("Peugeot", "Renault", "Citroën", "Volkswagen", "Kia", "Hyundai",
            "Fiat", "Toyota", "Dacia", "Seat", "Skoda", "Ford", "Opel", "Nissan", "Suzuki", "Chery", "Isuzu",
            "Mitsubishi", "Mercedes", "BMW", "Audi", "Chevrolet", "Mazda", "Honda", "Geely", "Mahindra", "Haval");

    private static final Map<String, String> ALIASES = Map.of("citroen", "Citroën", "vw", "Volkswagen",
            "mercedes-benz", "Mercedes", "golf", "Volkswagen", "bm", "BMW");

    private static final Pattern PRICE = Pattern.compile(
            "(\\d{1,6}(?:[.,]\\d{1,3})?)\\s*(?:dt|tnd|dinars?|د\\.?ت|دينارات|دينار|مليون|د|d)(?![\\p{L}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern YEAR = Pattern.compile("(?<![\\p{N}])(19[5-9]\\d|20[0-3]\\d)(?![\\p{N}])");

    private static final Pattern GENERATION = Pattern.compile("^\\s*(\\d{1,2}|iii|ii|iv)(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern FILLER = Pattern.compile(
            "(?<![\\p{L}])(?:بـ|ب|à|a|prix|سوم|السوم|le|la)(?![\\p{L}])", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Map<Category, List<String>> KEYWORDS = new LinkedHashMap<>();

    static {
        KEYWORDS.put(Category.ECLAIRAGE, List.of("phare", "feu", "optique", "antibrouillard", "فنار", "ضو"));
        KEYWORDS.put(Category.FREINAGE, List.of("frein", "disque", "étrier", "etrier", "plaquette", "فران"));
        KEYWORDS.put(Category.TRANSMISSION, List.of("boite", "boîte", "cardan", "embrayage", "pont", "بواط", "كردان"));
        KEYWORDS.put(Category.ELECTRICITE, List.of("alternateur", "démarreur", "demarreur", "calculateur", "batterie",
                "faisceau", "ديماراور", "ألترناتور"));
        KEYWORDS.put(Category.MOTEUR, List.of("moteur", "culasse", "injecteur", "turbo", "pompe", "radiateur",
                "carter", "موتور", "تيربو"));
        KEYWORDS.put(Category.JANTES_PNEUS, List.of("jante", "pneu", "roue", "جنط", "عجلة"));
        KEYWORDS.put(Category.INTERIEUR, List.of("siège", "siege", "tableau", "volant", "compteur", "ceinture",
                "كرسي", "فولان"));
        KEYWORDS.put(Category.CARROSSERIE, List.of("pare-choc", "parechoc", "pare choc", "capot", "porte", "aile",
                "rétro", "retro", "vitre", "coffre", "calandre", "باراشوك", "بارشوك", "كبو", "باب", "مراية"));
    }

    private CaptionParser() {
    }

    /**
     * Lit un texte libre.
     *
     * @param text  le texte envoyé
     * @param known les véhicules déjà présents sur le site, pour reconnaître les modèles
     * @return ce qui a pu être reconnu
     */
    public static Parsed parse(String text, List<Vehicle> known) {
        String rest = text == null ? "" : text.replaceAll("[\\r\\n\\t]+", " ").trim();
        BigDecimal price = null;
        Matcher pm = PRICE.matcher(rest);
        if (pm.find()) {
            price = new BigDecimal(pm.group(1).replace(',', '.'));
            rest = remove(rest, pm.start(), pm.end());
        }
        Integer year = null;
        Matcher ym = YEAR.matcher(rest);
        if (ym.find()) {
            year = Integer.valueOf(ym.group(1));
            rest = remove(rest, ym.start(), ym.end());
        }
        String make = null;
        String model = null;
        for (Vehicle v : known.stream().filter(v -> v.model() != null && v.model().length() >= 2)
                .sorted(Comparator.comparingInt((Vehicle v) -> v.model().length()).reversed()).toList()) {
            Matcher m = word(v.model()).matcher(rest);
            if (m.find()) {
                make = v.make();
                model = v.model();
                Matcher gen = GENERATION.matcher(rest.substring(m.end()));
                if (gen.find() && !model.matches(".*\\d$")) {
                    model = model + " " + gen.group(1).toUpperCase(Locale.ROOT);
                    rest = remove(rest, m.start(), m.end() + gen.end());
                } else {
                    rest = remove(rest, m.start(), m.end());
                }
                break;
            }
        }
        MakeMatch found = findMake(rest);
        if (found != null) {
            if (make == null) {
                make = found.make();
                Matcher next = Pattern.compile("^\\s*([\\p{L}\\p{N}-]{1,20})").matcher(rest.substring(found.end()));
                if (next.find() && !isPartWord(next.group(1))) {
                    model = capitalize(next.group(1));
                    rest = remove(rest, found.start(), found.end() + next.end());
                } else {
                    rest = remove(rest, found.start(), found.end());
                }
            } else if (found.make().equals(make)) {
                rest = remove(rest, found.start(), found.end());
            }
        }
        String part = FILLER.matcher(rest).replaceAll(" ").replaceAll("\\s{2,}", " ").replaceAll("^[\\s:,;.\\-–]+|[\\s:,;.\\-–]+$", "").trim();
        return new Parsed(make, model, year, price, part.isEmpty() ? null : capitalize(part), category(text));
    }

    /**
     * Devine la catégorie d'une pièce d'après ses mots-clés.
     *
     * @param text le texte décrivant la pièce
     * @return la catégorie, {@link Category#AUTRE} à défaut
     */
    public static Category category(String text) {
        String lower = text == null ? "" : text.toLowerCase(Locale.ROOT);
        for (Map.Entry<Category, List<String>> e : KEYWORDS.entrySet()) {
            for (String k : e.getValue()) {
                if (lower.contains(k)) {
                    return e.getKey();
                }
            }
        }
        return Category.AUTRE;
    }

    /**
     * Construit le titre d'une annonce.
     *
     * @param p le résultat de la lecture
     * @return un titre du type « Phare avant Renault Clio 3 »
     */
    public static String title(Parsed p) {
        String t = ((p.part() == null ? "Pièce" : p.part()) + " " + (p.make() == null ? "" : p.make()) + " "
                + (p.model() == null ? "" : p.model())).replaceAll("\\s{2,}", " ").trim();
        return t.length() > 140 ? t.substring(0, 140) : t;
    }

    private record MakeMatch(String make, int start, int end) {
    }

    private static MakeMatch findMake(String text) {
        for (String m : MAKES) {
            Matcher matcher = word(m).matcher(text);
            if (matcher.find()) {
                return new MakeMatch(m, matcher.start(), matcher.end());
            }
        }
        for (Map.Entry<String, String> a : ALIASES.entrySet()) {
            Matcher matcher = word(a.getKey()).matcher(text);
            if (!a.getKey().equals("golf") && matcher.find()) {
                return new MakeMatch(a.getValue(), matcher.start(), matcher.end());
            }
        }
        return null;
    }

    private static boolean isPartWord(String token) {
        String lower = token.toLowerCase(Locale.ROOT);
        return KEYWORDS.values().stream().flatMap(List::stream).anyMatch(k -> k.equals(lower) || lower.startsWith(k));
    }

    private static Pattern word(String w) {
        return Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(w) + "(?![\\p{L}\\p{N}])",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    private static String remove(String s, int start, int end) {
        return (s.substring(0, start) + " " + s.substring(end)).trim();
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }
}
