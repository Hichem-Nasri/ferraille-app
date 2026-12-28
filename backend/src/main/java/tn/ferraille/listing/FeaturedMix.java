package tn.ferraille.listing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;

/**
 * Mélange les annonces « À la une » avec les plus récentes : quelques annonces mises en avant, tirées au hasard,
 * passent en tête de la première page, et toutes les autres restent dans l'ordre chronologique.
 */
public final class FeaturedMix {

    /**
     * Nombre d'annonces « À la une » affichées en tête de la première page.
     */
    public static final int SLOTS = 3;

    private FeaturedMix() {
    }

    /**
     * @param recent   les annonces de la page, de la plus récente à la plus ancienne
     * @param featured les annonces « À la une » qui correspondent à la recherche
     * @param slots    le nombre maximum d'annonces « À la une » à placer en tête
     * @param random   le tirage au sort, pour faire tourner les annonces mises en avant
     * @param id       l'identifiant d'une annonce
     * @param <T>      le type d'annonce
     * @return les annonces tirées en tête, puis les annonces récentes sans doublon
     */
    public static <T> List<T> mix(List<T> recent, List<T> featured, int slots, Random random, Function<T, Long> id) {
        List<T> pool = new ArrayList<>(featured);
        Collections.shuffle(pool, random);
        List<T> top = pool.subList(0, Math.min(slots, pool.size()));
        Set<Long> topIds = new HashSet<>();
        top.forEach(t -> topIds.add(id.apply(t)));
        List<T> result = new ArrayList<>(top);
        recent.stream().filter(t -> !topIds.contains(id.apply(t))).forEach(result::add);
        return result;
    }
}
