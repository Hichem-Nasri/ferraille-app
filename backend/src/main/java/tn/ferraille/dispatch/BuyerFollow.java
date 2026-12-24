package tn.ferraille.dispatch;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Page « Ma demande » de l'acheteur : il y revient avec un lien personnel, sans compte, pour voir les vendeurs
 * qui ont sa pièce et les contacter depuis Ferraille.
 */
@Service
public class BuyerFollow {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Set<String> CHANNELS = Set.of("whatsapp", "appel");

    private final JdbcTemplate jdbc;
    private final DispatchService dispatch;

    private final tn.ferraille.match.RequestMatchService matches;

    public BuyerFollow(JdbcTemplate jdbc, DispatchService dispatch, tn.ferraille.match.RequestMatchService matches) {
        this.jdbc = jdbc;
        this.dispatch = dispatch;
        this.matches = matches;
    }

    /**
     * Une demande vue par son auteur.
     *
     * @param id          l'identifiant de la demande
     * @param make        la marque
     * @param model       le modèle
     * @param year        l'année, éventuellement absente
     * @param description la pièce recherchée
     * @param city        la ville
     * @param photoUrl    la photo jointe, éventuellement absente
     * @param status      OPEN ou CLOSED
     * @param createdAt   la date de la demande
     * @param sent        le nombre de vendeurs prévenus
     * @param answered    le nombre de vendeurs qui ont répondu
     * @param offers      les vendeurs qui ont la pièce
     * @param listings    les pièces publiées sur le site qui correspondent à la demande
     */
    public record MyRequest(Long id, String make, String model, Integer year, String description, String city,
                            String photoUrl, String status, Instant createdAt, int sent, int answered,
                            List<DispatchService.Offer> offers,
                            List<tn.ferraille.match.RequestMatchService.MatchedListing> listings) {
    }

    /**
     * Crée un jeton de suivi pour une nouvelle demande.
     *
     * @return un jeton de 24 caractères utilisable dans une adresse
     */
    public static String newToken() {
        byte[] bytes = new byte[18];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Indique si un jeton a la forme attendue, avant toute lecture en base.
     *
     * @param token le jeton reçu
     * @return vrai s'il peut correspondre à une demande
     */
    public static boolean validToken(String token) {
        return token != null && token.matches("[A-Za-z0-9_-]{16,32}");
    }

    /**
     * Lit la demande d'un acheteur à partir de son lien personnel.
     *
     * @param token le jeton de suivi
     * @return la demande, ou {@code null} si le lien est inconnu
     */
    @Transactional(readOnly = true)
    public MyRequest find(String token) {
        Long id = requestId(token);
        if (id == null) {
            return null;
        }
        Map<String, Object> r = jdbc.queryForMap("""
                select id, make, model, year, description, city, photo_url, status, created_at,
                       (select count(*) from request_dispatches d where d.request_id = p.id and d.sent_at is not null) as sent,
                       (select count(*) from request_dispatches d where d.request_id = p.id and d.answer is not null) as answered
                from part_requests p where id = ?""", id);
        return new MyRequest(id, (String) r.get("make"), (String) r.get("model"),
                r.get("year") == null ? null : ((Number) r.get("year")).intValue(), (String) r.get("description"),
                (String) r.get("city"), (String) r.get("photo_url"), (String) r.get("status"),
                ((java.sql.Timestamp) r.get("created_at")).toInstant(), ((Number) r.get("sent")).intValue(),
                ((Number) r.get("answered")).intValue(), dispatch.offers(id), matches.forRequest(id));
    }

    /**
     * Note que l'acheteur a contacté un vendeur depuis sa page.
     *
     * @param token    le jeton de suivi
     * @param sellerId le vendeur contacté
     * @param channel  whatsapp ou appel
     */
    @Transactional
    public void contacted(String token, Long sellerId, String channel) {
        Long id = requestId(token);
        if (id == null || !CHANNELS.contains(channel)) {
            return;
        }
        jdbc.update("""
                update request_dispatches set buyer_clicked_at = coalesce(buyer_clicked_at, now()), buyer_channel = ?
                where request_id = ? and seller_id = ? and answer = 'YES'""", channel, id, sellerId);
    }

    /**
     * L'acheteur signale qu'il n'arrive pas à joindre un vendeur qui a répondu « je l'ai » : la réponse est mise en
     * doute et n'est plus montrée, et la demande reste ouverte pour les autres vendeurs.
     *
     * @param token    le jeton de suivi
     * @param sellerId le vendeur injoignable
     * @return vrai si la réponse a été mise en doute
     */
    @Transactional
    public boolean unreachable(String token, Long sellerId) {
        Long id = requestId(token);
        return id != null && jdbc.update("""
                update request_dispatches set answer = 'DOUTE'
                where request_id = ? and seller_id = ? and answer = 'YES'""", id, sellerId) > 0;
    }

    /**
     * Ferme la demande quand l'acheteur a trouvé sa pièce, pour ne plus déranger les vendeurs.
     *
     * @param token le jeton de suivi
     * @return vrai si la demande a été fermée
     */
    @Transactional
    public boolean close(String token) {
        Long id = requestId(token);
        return id != null && jdbc.update("update part_requests set status = 'CLOSED' where id = ? and status = 'OPEN'", id) > 0;
    }

    /**
     * Enregistre l'avis de l'acheteur sur un vendeur qui a répondu avoir sa pièce. L'acheteur n'a pas besoin de compte :
     * son lien personnel prouve qu'il a fait la demande, et seul un vendeur qui a répondu « je l'ai » peut être noté.
     *
     * @param token    le jeton de suivi
     * @param sellerId le vendeur noté
     * @param rating   la note, de 1 à 5
     * @param comment  le commentaire, éventuellement vide
     * @return vrai si l'avis a été enregistré
     */
    @Transactional
    public boolean review(String token, Long sellerId, int rating, String comment) {
        Long id = requestId(token);
        if (id == null || rating < 1 || rating > 5) {
            return false;
        }
        Long buyerId = jdbc.queryForObject("select user_id from part_requests where id = ?", Long.class, id);
        Integer answered = jdbc.queryForObject("""
                select count(*) from request_dispatches where request_id = ? and seller_id = ? and answer = 'YES'""",
                Integer.class, id, sellerId);
        if (buyerId == null || buyerId.equals(sellerId) || answered == null || answered == 0) {
            return false;
        }
        String text = comment == null || comment.isBlank() ? null : comment.trim();
        if (text != null && text.length() > 500) {
            text = text.substring(0, 500);
        }
        jdbc.update("""
                insert into reviews (seller_id, author_id, rating, comment) values (?, ?, ?, ?)
                on conflict (seller_id, author_id) do update set rating = excluded.rating, comment = excluded.comment""",
                sellerId, buyerId, rating, text);
        return true;
    }

    private Long requestId(String token) {
        if (!validToken(token)) {
            return null;
        }
        List<Long> ids = jdbc.queryForList("select id from part_requests where buyer_token = ?", Long.class, token);
        return ids.isEmpty() ? null : ids.get(0);
    }
}
