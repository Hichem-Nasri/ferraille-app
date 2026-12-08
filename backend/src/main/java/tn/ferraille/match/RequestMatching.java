package tn.ferraille.match;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Règles qui décident si une annonce répond à une demande de pièce.
 */
public final class RequestMatching {

    /**
     * Résultat de la comparaison entre une demande et une annonce.
     */
    public enum Verdict {
        NONE, WEAK, STRONG
    }

    private static final Set<String> STOP_WORDS = Set.of(
            "pour", "piece", "pieces", "avec", "sans", "voiture", "occasion", "cherche", "besoin", "bonjour", "salut",
            "merci", "etat", "bon", "tres", "neuf", "origine", "original", "complet", "complete", "dans", "sur", "plus",
            "avant", "arriere", "gauche", "droit", "droite", "cote", "modele", "version", "annee", "essence", "diesel",
            "gasoil", "mazout", "moteur1", "auto", "prix", "vend", "vends", "vente", "disponible", "urgent", "svp");

    private static final List<List<String>> SYNONYMS = List.of(
            List.of("phare", "optique", "feu", "projecteur"),
            List.of("boite", "bv", "vitesse", "vitesses"),
            List.of("retroviseur", "retro"),
            List.of("parechoc", "pare", "choc", "bouclier"),
            List.of("porte", "portiere"),
            List.of("demarreur", "demareur"),
            List.of("embrayage", "ambreyage"),
            List.of("jante", "jantes", "roue"),
            List.of("volant", "voulant"),
            List.of("serrure", "verrou", "fermeture"));

    private RequestMatching() {
    }

    /**
     * Compare une demande à une annonce.
     *
     * @param reqMake       marque demandée
     * @param reqModel      modèle demandé
     * @param reqYear       année demandée, ou {@code null}
     * @param reqCategory   catégorie demandée, ou {@code null}
     * @param reqText       description de la demande
     * @param fitMake       marque compatible de l'annonce
     * @param fitModel      modèle compatible de l'annonce
     * @param yearFrom      première année compatible, ou {@code null}
     * @param yearTo        dernière année compatible, ou {@code null}
     * @param listCategory  catégorie de l'annonce, ou {@code null}
     * @param listText      titre et description de l'annonce
     * @return {@link Verdict#STRONG} si la pièce et la voiture correspondent, {@link Verdict#WEAK} si seules la voiture
     * et la catégorie correspondent, {@link Verdict#NONE} sinon
     */
    public static Verdict compare(String reqMake, String reqModel, Integer reqYear, String reqCategory, String reqText,
                                  String fitMake, String fitModel, Integer yearFrom, Integer yearTo,
                                  String listCategory, String listText) {
        if (!normalize(reqMake).equals(normalize(fitMake)) || normalize(reqMake).isEmpty()) {
            return Verdict.NONE;
        }
        if (!modelMatches(reqModel, fitModel) || !yearMatches(reqYear, yearFrom, yearTo)) {
            return Verdict.NONE;
        }
        if (sharesPartWord(reqText, listText, reqMake, reqModel, fitModel)) {
            return Verdict.STRONG;
        }
        if (reqCategory != null && reqCategory.equals(listCategory)) {
            return Verdict.WEAK;
        }
        return Verdict.NONE;
    }

    static boolean modelMatches(String reqModel, String fitModel) {
        List<String> req = tokens(reqModel);
        List<String> fit = tokens(fitModel);
        if (req.isEmpty() || fit.isEmpty() || normalize(reqModel).startsWith("tous modeles")
                || normalize(fitModel).startsWith("tous modeles")) {
            return true;
        }
        String reqName = firstWord(req);
        String fitName = firstWord(fit);
        if (reqName.isEmpty() || fitName.isEmpty() || !(req.contains(fitName) || fit.contains(reqName))) {
            return false;
        }
        String reqGen = generation(req);
        String fitGen = generation(fit);
        return reqGen.isEmpty() || fitGen.isEmpty() || reqGen.equals(fitGen);
    }

    static boolean yearMatches(Integer year, Integer from, Integer to) {
        if (year == null) {
            return true;
        }
        if (from != null && year < from - 1) {
            return false;
        }
        return to == null || year <= to + 1;
    }

    static boolean sharesPartWord(String reqText, String listText, String... carWords) {
        Set<String> ignored = new LinkedHashSet<>();
        for (String w : carWords) {
            ignored.addAll(tokens(w));
        }
        Set<String> req = significant(reqText, ignored);
        Set<String> list = significant(listText, ignored);
        for (String w : req) {
            if (list.contains(w)) {
                return true;
            }
        }
        return false;
    }

    private static Set<String> significant(String text, Set<String> ignored) {
        Set<String> out = new LinkedHashSet<>();
        for (String t : tokens(text)) {
            if (t.length() < 3 || STOP_WORDS.contains(t) || ignored.contains(t) || t.chars().allMatch(Character::isDigit)) {
                continue;
            }
            out.add(canonical(stem(t)));
        }
        return out;
    }

    private static String canonical(String word) {
        for (List<String> group : SYNONYMS) {
            if (group.contains(word)) {
                return group.get(0);
            }
        }
        return word;
    }

    private static String stem(String word) {
        if (word.length() > 4 && (word.endsWith("s") || word.endsWith("x"))) {
            return word.substring(0, word.length() - 1);
        }
        return word;
    }

    private static String firstWord(List<String> tokens) {
        return tokens.stream().filter(t -> !t.chars().allMatch(Character::isDigit) || t.length() >= 3).findFirst().orElse("");
    }

    private static String generation(List<String> tokens) {
        return tokens.stream().skip(1).filter(t -> t.length() <= 2 && t.chars().allMatch(Character::isDigit))
                .findFirst().orElse("");
    }

    static List<String> tokens(String text) {
        String n = normalize(text);
        return n.isEmpty() ? List.of() : Arrays.stream(n.split(" ")).filter(s -> !s.isEmpty()).toList();
    }

    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String noAccents = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return noAccents.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{Nd}]+", " ").trim();
    }
}
