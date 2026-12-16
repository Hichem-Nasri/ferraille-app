package tn.ferraille.dispatch;

/**
 * Règle qui distingue les vendeurs qui répondent aux demandes des clients.
 */
public final class Responsiveness {

    /** Fenêtre d'observation des réponses, en jours. */
    public static final int WINDOW_DAYS = 60;

    private Responsiveness() {
    }

    /**
     * Indique si un vendeur mérite le badge « répond vite ».
     *
     * @param answered le nombre de demandes auxquelles il a répondu sur la période
     * @param received le nombre de demandes reçues sur la période
     * @return {@code true} s'il a répondu au moins deux fois et à au moins un quart des demandes
     */
    public static boolean fast(long answered, long received) {
        return answered >= 2 && received > 0 && answered * 4 >= received;
    }
}
