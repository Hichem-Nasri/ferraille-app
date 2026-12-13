package tn.ferraille.match;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Règles qui décident si une annonce répond à une demande de pièce : même voiture et même pièce.
 */
public final class RequestMatching {

    /**
     * Résultat de la comparaison entre une demande et une annonce.
     */
    public enum Verdict {
        NONE, STRONG
    }

    private static final Set<String> STOP_WORDS = Set.of(
            "pour", "piece", "pieces", "avec", "sans", "voiture", "occasion", "cherche", "besoin", "bonjour", "salut",
            "merci", "etat", "bon", "tres", "neuf", "origine", "original", "complet", "complete", "dans", "sur", "plus",
            "avant", "arriere", "gauche", "droit", "droite", "cote", "modele", "version", "annee", "essence", "diesel",
            "gasoil", "mazout", "moteur1", "auto", "prix", "vend", "vends", "vente", "disponible", "urgent", "svp",
            "conducteur", "passager", "phase", "les", "des", "une", "tous", "toutes", "casse", "pas", "cher", "bien");

    private static final Map<String, String> PHRASES = new LinkedHashMap<>();

    static {
        PHRASES.put("pare soleil", "paresoleil");
        PHRASES.put("pare choc", "parechoc");
        PHRASES.put("pare chocs", "parechoc");
        PHRASES.put("pare brise", "parebrise");
        PHRASES.put("essuie glace", "essuieglace");
        PHRASES.put("leve vitre", "levevitre");
        PHRASES.put("porte bagage", "portebagage");
        PHRASES.put("porte bagages", "portebagage");
        PHRASES.put("volant moteur", "volantmoteur");
        PHRASES.put("volant moteurs", "volantmoteur");
        PHRASES.put("cache chaine", "cachechaine");
        PHRASES.put("cache moteur", "cachemoteur");
        PHRASES.put("pompe eau", "pompeeau");
        PHRASES.put("pompe essence", "pompecarburant");
        PHRASES.put("pompe carburant", "pompecarburant");
        PHRASES.put("pompe gasoil", "pompecarburant");
        PHRASES.put("pompe injection", "pompeinjection");
        PHRASES.put("pompe vide", "pompevide");
        PHRASES.put("pompe direction", "pompedirection");
        PHRASES.put("pompe assistee", "pompedirection");
        PHRASES.put("boite vitesse", "boite");
        PHRASES.put("boite vitesses", "boite");
        PHRASES.put("boite gant", "boitegant");
        PHRASES.put("boite gants", "boitegant");
        PHRASES.put("bloc moteur", "moteur");
        PHRASES.put("tableau bord", "tableaubord");
        PHRASES.put("feu stop", "feuarriere");
        PHRASES.put("feu arriere", "feuarriere");
        PHRASES.put("feux arriere", "feuarriere");
        PHRASES.put("feu avant", "phare");
        PHRASES.put("feux avant", "phare");
        PHRASES.put("anti brouillard", "antibrouillard");
        PHRASES.put("sonde lambda", "lambda");
        PHRASES.put("corps papillon", "papillon");
        PHRASES.put("kit embrayage", "embrayage");
        PHRASES.put("vanne egr", "egr");
    }

    private static final Map<String, String> PARTS = new HashMap<>();

    private static final Set<String> GENERIC = Set.of(
            "capteur", "pompe", "cable", "calculateur", "support", "joint", "kit", "bloc", "module", "boitier",
            "commande", "durite", "contacteur", "faisceau", "filtre", "relais", "interrupteur", "bouton", "vanne",
            "tuyau", "flexible", "cache", "couvercle", "carter", "bras", "barre", "electrovanne", "moteur");

    static {
        part("moteur", "moteur", "موتور", "موتير", "موطور");
        part("boite", "boite", "bv", "vitesse", "vitesses", "fitas", "فيتاس", "بواط");
        part("turbo", "turbo", "تيربو");
        part("phare", "phare", "optique", "projecteur", "feu", "feux", "ضو", "فنار");
        part("feuarriere", "feuarriere", "stop");
        part("antibrouillard", "antibrouillard");
        part("retroviseur", "retroviseur", "retro", "ريتروفيزور", "مراية");
        part("parechoc", "parechoc", "bouclier", "باشوك");
        part("porte", "porte", "portiere", "بورت", "باب");
        part("capot", "capot", "كابو");
        part("aile", "aile");
        part("hayon", "hayon", "coffre", "malle");
        part("vitre", "vitre", "glace", "custode");
        part("parebrise", "parebrise");
        part("siege", "siege", "sieges", "salon", "banquette");
        part("tableaubord", "tableaubord", "compteur");
        part("volant", "volant", "voulant");
        part("volantmoteur", "volantmoteur");
        part("airbag", "airbag");
        part("demarreur", "demarreur", "demareur", "دمارور");
        part("alternateur", "alternateur");
        part("compresseur", "compresseur");
        part("climatisation", "clim", "climatisation", "climatiseur");
        part("radiateur", "radiateur", "رادياتور");
        part("ventilateur", "ventilateur", "ventilo");
        part("embrayage", "embrayage", "ambreyage");
        part("cremaillere", "cremaillere", "cremailleur", "cremaillaire");
        part("amortisseur", "amortisseur");
        part("ressort", "ressort");
        part("triangle", "triangle");
        part("fusee", "fusee", "fisou", "fuse");
        part("rotule", "rotule");
        part("cardan", "cardan", "transmission");
        part("etrier", "etrier");
        part("disque", "disque");
        part("plaquette", "plaquette");
        part("jante", "jante", "jantes", "roue", "pneu", "pneus", "جانت");
        part("injecteur", "injecteur");
        part("culasse", "culasse");
        part("collecteur", "collecteur");
        part("echappement", "echappement", "silencieux", "pot");
        part("catalyseur", "catalyseur");
        part("egr", "egr");
        part("papillon", "papillon");
        part("debitmetre", "debitmetre");
        part("bobine", "bobine");
        part("abs", "abs");
        part("ecran", "ecran");
        part("radio", "radio", "autoradio", "poste");
        part("essuieglace", "essuieglace", "balai");
        part("levevitre", "levevitre");
        part("serrure", "serrure", "verrou", "fermeture", "neiman");
        part("poignee", "poignee");
        part("plafonnier", "plafonnier", "plaffonier");
        part("paresoleil", "paresoleil");
        part("accelerateur", "accelerateur");
        part("lambda", "lambda");
        part("reniflard", "reniflard");
        part("membrane", "membrane");
        part("courroie", "courroie", "distribution");
        part("cachechaine", "cachechaine");
        part("cachemoteur", "cachemoteur");
        part("reservoir", "reservoir");
        part("pompeeau", "pompeeau");
        part("pompecarburant", "pompecarburant");
        part("pompeinjection", "pompeinjection");
        part("pompevide", "pompevide");
        part("pompedirection", "pompedirection");
        part("portebagage", "portebagage");
        part("boitegant", "boitegant");
        part("calandre", "calandre", "grille");
        part("spoiler", "spoiler", "becquet");
        part("aerateur", "aerateur", "aeration");
        part("chauffage", "chauffage");
        part("klaxon", "klaxon");
        part("batterie", "batterie");
        for (String g : GENERIC) {
            PARTS.putIfAbsent(g, g);
        }
    }

    private static void part(String canonical, String... words) {
        for (String w : words) {
            PARTS.put(w, canonical);
        }
    }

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
     * @return {@link Verdict#STRONG} si la voiture et la pièce correspondent, {@link Verdict#NONE} sinon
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
        if (generationConflict(reqModel, reqText, fitModel, listText)) {
            return Verdict.NONE;
        }
        return samePart(reqText, listText, reqMake, reqModel, fitModel) ? Verdict.STRONG : Verdict.NONE;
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

    static boolean generationConflict(String reqModel, String reqText, String fitModel, String listText) {
        String name = firstWord(tokens(reqModel));
        if (name.isEmpty()) {
            name = firstWord(tokens(fitModel));
        }
        if (name.isEmpty()) {
            return false;
        }
        Set<String> wanted = new LinkedHashSet<>(gensAfter(name, tokens(reqModel)));
        wanted.addAll(gensAfter(name, tokens(reqText)));
        Set<String> offered = new LinkedHashSet<>(gensAfter(name, tokens(fitModel)));
        offered.addAll(gensAfter(name, tokens(listText)));
        if (wanted.isEmpty() || offered.isEmpty()) {
            return false;
        }
        for (String g : wanted) {
            if (offered.contains(g)) {
                return false;
            }
        }
        return true;
    }

    private static Set<String> gensAfter(String name, List<String> tokens) {
        Set<String> out = new LinkedHashSet<>();
        for (int i = 0; i < tokens.size(); i++) {
            String t = tokens.get(i);
            if (t.equals(name) && i + 1 < tokens.size() && isGeneration(tokens.get(i + 1))) {
                out.add(tokens.get(i + 1));
            } else if (t.startsWith(name) && t.length() > name.length() && isGeneration(t.substring(name.length()))) {
                out.add(t.substring(name.length()));
            }
        }
        return out;
    }

    private static boolean isGeneration(String t) {
        return !t.isEmpty() && t.length() <= 2 && t.chars().allMatch(Character::isDigit);
    }

    static boolean samePart(String reqText, String listText, String... carWords) {
        Set<String> ignored = new LinkedHashSet<>();
        for (String w : carWords) {
            ignored.addAll(tokens(w));
        }
        List<String> reqTokens = phrased(reqText);
        List<String> listTokens = phrased(listText);
        if (positionConflict(reqTokens, listTokens)) {
            return false;
        }
        Set<String> reqParts = parts(reqTokens);
        Set<String> listParts = parts(listTokens);
        if (reqParts.isEmpty() || listParts.isEmpty()) {
            Set<String> req = significant(reqTokens, ignored);
            Set<String> list = significant(listTokens, ignored);
            req.retainAll(list);
            return req.size() >= 2;
        }
        Set<String> shared = new LinkedHashSet<>(reqParts);
        shared.retainAll(listParts);
        if (shared.isEmpty()) {
            return false;
        }
        Set<String> reqSpecific = specific(reqParts);
        Set<String> listSpecific = specific(listParts);
        if (reqSpecific.isEmpty() && listSpecific.isEmpty()) {
            return true;
        }
        if (reqSpecific.isEmpty() || listSpecific.isEmpty()) {
            return false;
        }
        Set<String> sharedSpecific = new LinkedHashSet<>(reqSpecific);
        sharedSpecific.retainAll(listSpecific);
        return !sharedSpecific.isEmpty();
    }

    private static boolean positionConflict(List<String> req, List<String> list) {
        return exclusive(req, list, "avant", "arriere") || exclusive(req, list, "gauche", "droit", "droite");
    }

    private static boolean exclusive(List<String> req, List<String> list, String first, String... others) {
        boolean reqFirst = req.contains(first);
        boolean listFirst = list.contains(first);
        boolean reqOther = Arrays.stream(others).anyMatch(req::contains);
        boolean listOther = Arrays.stream(others).anyMatch(list::contains);
        return reqFirst && !reqOther && listOther && !listFirst || reqOther && !reqFirst && listFirst && !listOther;
    }

    private static Set<String> parts(List<String> tokens) {
        Set<String> out = new LinkedHashSet<>();
        for (String t : tokens) {
            String p = PARTS.get(t);
            if (p == null) {
                p = PARTS.get(stem(t));
            }
            if (p != null) {
                out.add(p);
            }
        }
        return out;
    }

    private static Set<String> specific(Set<String> parts) {
        Set<String> out = new LinkedHashSet<>(parts);
        out.removeAll(GENERIC);
        return out;
    }

    private static List<String> phrased(String text) {
        String n = " " + normalize(text).replaceAll("\\b(a|de|du|d|des|la|le|l|et)\\b", " ").replaceAll(" +", " ") + " ";
        for (Map.Entry<String, String> e : PHRASES.entrySet()) {
            n = n.replace(" " + e.getKey() + " ", " " + e.getValue() + " ");
        }
        return tokens(n);
    }

    private static Set<String> significant(List<String> tokens, Set<String> ignored) {
        Set<String> out = new LinkedHashSet<>();
        for (String t : tokens) {
            if (t.length() < 3 || STOP_WORDS.contains(t) || ignored.contains(t) || t.chars().allMatch(Character::isDigit)) {
                continue;
            }
            String p = PARTS.get(stem(t));
            out.add(p != null ? p : stem(t));
        }
        return out;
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
        return tokens.stream().skip(1).filter(RequestMatching::isGeneration).findFirst().orElse("");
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
