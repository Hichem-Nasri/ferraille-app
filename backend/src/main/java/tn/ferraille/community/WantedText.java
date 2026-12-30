package tn.ferraille.community;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Reconnaît une annonce qui est en fait une recherche de pièce (« je cherche… »).
 */
public final class WantedText {

    private static final Pattern WANTED = Pattern.compile(
            "(^|[^\\p{L}])(je cherche|cherche|recherche|besoin d|il me faut|qui a|qui aurait|nlawej|nlawij|nlawjo|ndawer|n7eb|nheb)([^\\p{L}]|$)"
                    + "|نلوج|نلوّج|ندور|ندوّر|نحب على|محتاج|يلزمني|شكون عندو|اشكون عندو|نلقى");

    private WantedText() {
    }

    /**
     * Indique si le texte ressemble à une recherche plutôt qu'à une vente.
     *
     * @param text titre ou description de l'annonce
     * @return {@code true} si le texte exprime une recherche
     */
    public static boolean looksWanted(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String plain = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        return WANTED.matcher(plain).find() || WANTED.matcher(text).find();
    }
}
