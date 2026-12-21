package tn.ferraille.favorite;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.ferraille.common.ApiException;
import tn.ferraille.push.PushService;

/**
 * Favoris des visiteurs, identifiés par une clé anonyme propre à leur navigateur.
 * Le vendeur est prévenu au plus une fois par jour et par pièce quand elle est ajoutée en favori.
 */
@Service
public class FavoriteService {

    private final JdbcTemplate jdbc;
    private final PushService pushService;

    public FavoriteService(JdbcTemplate jdbc, PushService pushService) {
        this.jdbc = jdbc;
        this.pushService = pushService;
    }

    /**
     * Ajoute une pièce aux favoris d'un visiteur et prévient le vendeur la première fois.
     *
     * @param listingId l'annonce
     * @param key       la clé anonyme du visiteur
     * @return le nombre total de favoris de l'annonce
     */
    @Transactional
    public int add(Long listingId, String key) {
        String clean = cleanKey(key);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select seller_id, title, status from listings where id = ?", listingId);
        if (rows.isEmpty() || !"ACTIVE".equals(rows.get(0).get("status"))) {
            throw ApiException.notFound("Annonce introuvable");
        }
        Integer recent = jdbc.queryForObject(
                "select count(*) from listing_favorites where client_key = ? and created_at > now() - interval '1 hour'",
                Integer.class, clean);
        if (recent != null && recent >= 40) {
            throw ApiException.badRequest("Trop de favoris d'un coup, réessaie plus tard");
        }
        int inserted = jdbc.update("""
                insert into listing_favorites (listing_id, client_key) values (?, ?)
                on conflict do nothing""", listingId, clean);
        if (inserted > 0) {
            jdbc.update("update listings set favorites_count = favorites_count + 1 where id = ?", listingId);
            Long sellerId = ((Number) rows.get(0).get("seller_id")).longValue();
            int first = jdbc.update("""
                    update listings set favorite_notified_at = now()
                    where id = ? and (favorite_notified_at is null or favorite_notified_at < now() - interval '24 hours')""",
                    listingId);
            if (first == 0) {
                return count(listingId);
            }
            pushService.notifyDevices(sellerId, "❤️ Ta pièce plaît !",
                    "Quelqu'un a ajouté « " + rows.get(0).get("title") + " » à ses favoris.", "/mes-annonces");
        }
        return count(listingId);
    }

    /**
     * Retire une pièce des favoris d'un visiteur.
     *
     * @param listingId l'annonce
     * @param key       la clé anonyme du visiteur
     * @return le nombre total de favoris de l'annonce
     */
    @Transactional
    public int remove(Long listingId, String key) {
        int deleted = jdbc.update("delete from listing_favorites where listing_id = ? and client_key = ?",
                listingId, cleanKey(key));
        if (deleted > 0) {
            jdbc.update("update listings set favorites_count = greatest(favorites_count - 1, 0) where id = ?", listingId);
        }
        return count(listingId);
    }

    private int count(Long listingId) {
        Integer n = jdbc.queryForObject("select favorites_count from listings where id = ?", Integer.class, listingId);
        return n == null ? 0 : n;
    }

    private String cleanKey(String key) {
        String clean = key == null ? "" : key.replaceAll("[^A-Za-z0-9-]", "");
        if (clean.length() < 16 || clean.length() > 64) {
            throw ApiException.badRequest("Clé invalide");
        }
        return clean;
    }
}
