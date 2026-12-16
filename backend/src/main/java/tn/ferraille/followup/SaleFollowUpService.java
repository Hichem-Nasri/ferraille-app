package tn.ferraille.followup;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import tn.ferraille.common.ApiException;
import tn.ferraille.feedback.FeedbackService;
import tn.ferraille.push.PushService;

/**
 * Demande à l'acheteur, deux jours après la réponse positive d'un vendeur, s'il a acheté la pièce.
 */
@Service
public class SaleFollowUpService {

    /**
     * Ce que voit l'acheteur en ouvrant le lien de suivi.
     *
     * @param sellerName le vendeur qui a répondu
     * @param piece      la pièce demandée
     * @param answer     la réponse déjà donnée, ou {@code null}
     */
    public record FollowUpView(String sellerName, String piece, String answer) {
    }

    /** Délai avant de relancer l'acheteur. */
    public static final Duration DELAY = Duration.ofDays(2);

    private static final Set<String> ANSWERS = Set.of("BOUGHT", "ANSWERED", "NO_ANSWER");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbc;
    private final PushService push;
    private final FeedbackService feedback;

    public SaleFollowUpService(JdbcTemplate jdbc, PushService push, FeedbackService feedback) {
        this.jdbc = jdbc;
        this.push = push;
        this.feedback = feedback;
    }

    /**
     * Indique si une réponse positive doit déclencher la relance de l'acheteur.
     *
     * @param answeredAt la date de la réponse du vendeur
     * @param now        l'instant présent
     * @return {@code true} entre deux et quatorze jours après la réponse
     */
    public static boolean due(Instant answeredAt, Instant now) {
        return answeredAt != null && !answeredAt.plus(DELAY).isAfter(now) && answeredAt.plus(Duration.ofDays(14)).isAfter(now);
    }

    /**
     * Relance les acheteurs dont un vendeur a répondu « oui » il y a au moins deux jours.
     *
     * @return le nombre d'acheteurs relancés
     */
    public int sendDue() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select d.id, d.answered_at, r.user_id, r.make, r.model, r.description,
                       coalesce(nullif(u.shop_name, ''), u.full_name) as seller_name
                from request_dispatches d
                join part_requests r on r.id = d.request_id
                join users u on u.id = d.seller_id
                where d.answer = 'YES' and d.followup_at is null
                  and d.answered_at between now() - interval '14 days' and now() - interval '2 days'
                order by d.answered_at
                limit 50""");
        int sent = 0;
        for (Map<String, Object> row : rows) {
            Instant answeredAt = ((java.sql.Timestamp) row.get("answered_at")).toInstant();
            if (!due(answeredAt, Instant.now())) {
                continue;
            }
            String token = newToken();
            int updated = jdbc.update("""
                    update request_dispatches set followup_token = ?, followup_at = now()
                    where id = ? and followup_at is null""", token, row.get("id"));
            if (updated == 0 || row.get("user_id") == null) {
                continue;
            }
            String piece = piece(row);
            String seller = row.get("seller_name") == null ? "Un vendeur" : String.valueOf(row.get("seller_name")).trim();
            push.notifyUser(((Number) row.get("user_id")).longValue(), "🔧 Tu as trouvé ta pièce ?",
                    seller + " t'a répondu pour " + piece + ". Dis-nous en un clic si tu l'as achetée.",
                    "/suivi/" + token);
            sent++;
        }
        return sent;
    }

    /**
     * Affiche la relance correspondant à un lien.
     *
     * @param token le jeton du lien de suivi
     * @return le vendeur, la pièce et la réponse éventuelle
     */
    public FollowUpView view(String token) {
        Map<String, Object> row = find(token);
        return new FollowUpView((String) row.get("seller_name"), piece(row), (String) row.get("followup_answer"));
    }

    /**
     * Enregistre la réponse de l'acheteur.
     *
     * @param token  le jeton du lien de suivi
     * @param answer BOUGHT, ANSWERED ou NO_ANSWER
     * @return la relance mise à jour
     */
    public FollowUpView answer(String token, String answer) {
        if (answer == null || !ANSWERS.contains(answer)) {
            throw ApiException.badRequest("Réponse inconnue");
        }
        Map<String, Object> row = find(token);
        if (row.get("followup_answer") == null) {
            feedback.record(new FeedbackService.FeedbackCreate(null, ((Number) row.get("seller_id")).longValue(),
                    ((Number) row.get("request_id")).longValue(), answer, null, "suivi"), false);
            if ("BOUGHT".equals(answer)) {
                push.notifyAdmins("🎉 Vente confirmée", "Achat auprès de " + row.get("seller_name") + " : " + piece(row), "/admin");
            }
        }
        return view(token);
    }

    private Map<String, Object> find(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{16,40}")) {
            throw ApiException.notFound("Lien invalide");
        }
        try {
            return jdbc.queryForMap("""
                    select d.seller_id, d.request_id, r.make, r.model, r.description,
                           coalesce(nullif(u.shop_name, ''), u.full_name) as seller_name,
                           (select f.answer from contact_feedback f
                            where f.request_id = d.request_id and f.seller_id = d.seller_id and f.source = 'suivi'
                            order by f.created_at desc limit 1) as followup_answer
                    from request_dispatches d
                    join part_requests r on r.id = d.request_id
                    join users u on u.id = d.seller_id
                    where d.followup_token = ?""", token);
        } catch (EmptyResultDataAccessException e) {
            throw ApiException.notFound("Lien invalide ou expiré");
        }
    }

    private static String piece(Map<String, Object> row) {
        String text = (row.get("make") + " " + row.get("model")).trim() + " · "
                + String.valueOf(row.get("description")).replaceAll("\\s+", " ").trim();
        return text.length() > 90 ? text.substring(0, 89) + "…" : text;
    }

    private static String newToken() {
        byte[] bytes = new byte[18];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
