package tn.ferraille.feedback;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.ferraille.message.MessageService;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Retours des acheteurs après un contact : le vendeur a-t-il répondu, la pièce a-t-elle été achetée.
 */
@Service
public class FeedbackService {

    private static final Set<String> ANSWERS = Set.of("BOUGHT", "ANSWERED", "NO_ANSWER");
    private static final Set<String> CHANNELS = Set.of("whatsapp", "appel", "messenger", "message");

    /**
     * Retour envoyé par le navigateur de l'acheteur.
     *
     * @param listingId annonce contactée, si le contact venait d'une annonce
     * @param sellerId  vendeur contacté, si le contact venait d'une demande
     * @param requestId demande d'origine, si le contact venait d'une demande
     * @param answer    BOUGHT, ANSWERED ou NO_ANSWER
     * @param channel   canal utilisé pour le contact
     * @param source    source de la visite
     */
    public record FeedbackCreate(Long listingId, Long sellerId, Long requestId, String answer, String channel,
                                 String source) {
    }

    /**
     * Retour affiché dans l'administration.
     *
     * @param listingId   annonce concernée
     * @param listingTitle titre de l'annonce
     * @param sellerId    vendeur concerné
     * @param sellerName  nom du vendeur
     * @param answer      réponse de l'acheteur
     * @param channel     canal du contact
     * @param createdAt   date du retour
     */
    public record AdminFeedback(Long listingId, String listingTitle, Long sellerId, String sellerName, String answer,
                                String channel, Instant createdAt) {
    }

    /**
     * Synthèse des retours pour l'administration.
     *
     * @param totals compteurs par réponse
     * @param latest derniers retours
     */
    public record FeedbackSummary(Map<String, Object> totals, List<AdminFeedback> latest) {
    }

    private final JdbcTemplate jdbc;
    private final SaleConfirmation saleConfirmation;

    public FeedbackService(JdbcTemplate jdbc, SaleConfirmation saleConfirmation) {
        this.jdbc = jdbc;
        this.saleConfirmation = saleConfirmation;
    }

    /**
     * Enregistre un retour d'acheteur ; un retour invalide est ignoré.
     *
     * @param body retour reçu
     * @param test retour fait par l'équipe, exclu des statistiques
     */
    @Transactional
    public void record(FeedbackCreate body, boolean test) {
        if (body == null || body.answer() == null || !ANSWERS.contains(body.answer())) {
            return;
        }
        Long sellerId = body.sellerId();
        if (body.listingId() != null) {
            List<Long> owner = jdbc.queryForList("select seller_id from listings where id = ?", Long.class, body.listingId());
            if (owner.isEmpty()) {
                return;
            }
            sellerId = owner.get(0);
        } else if (sellerId == null
                || jdbc.queryForObject("select count(*) from users where id = ?", Integer.class, sellerId) == 0) {
            return;
        }
        Long requestId = body.requestId();
        if (requestId != null
                && jdbc.queryForObject("select count(*) from part_requests where id = ?", Integer.class, requestId) == 0) {
            requestId = null;
        }
        String channel = body.channel() != null && CHANNELS.contains(body.channel()) ? body.channel() : null;
        Long feedbackId = jdbc.queryForObject("""
                insert into contact_feedback (listing_id, seller_id, request_id, answer, channel, source, is_test)
                values (?, ?, ?, ?, ?, ?, ?) returning id""", Long.class,
                body.listingId(), sellerId, requestId, body.answer(), channel,
                MessageService.cleanSource(body.source()), test);
        if ("BOUGHT".equals(body.answer()) && !test) {
            saleConfirmation.queue(body.listingId(), feedbackId);
        }
    }

    /**
     * Synthèse des retours d'acheteurs, hors tests.
     *
     * @return compteurs et derniers retours
     */
    @Transactional(readOnly = true)
    public FeedbackSummary summary() {
        Map<String, Object> totals = jdbc.queryForMap("""
                select count(*) filter (where answer = 'BOUGHT') as bought,
                       count(*) filter (where answer = 'ANSWERED') as answered,
                       count(*) filter (where answer = 'NO_ANSWER') as no_answer,
                       count(*) as total
                from contact_feedback where not is_test""");
        List<AdminFeedback> latest = jdbc.query("""
                select f.listing_id, l.title, f.seller_id, coalesce(nullif(u.shop_name, ''), u.full_name) as seller_name,
                       f.answer, f.channel, f.created_at
                from contact_feedback f
                left join listings l on l.id = f.listing_id
                left join users u on u.id = f.seller_id
                where not f.is_test
                order by f.created_at desc limit 50""",
                (rs, i) -> new AdminFeedback((Long) rs.getObject("listing_id"), rs.getString("title"),
                        (Long) rs.getObject("seller_id"), rs.getString("seller_name"), rs.getString("answer"),
                        rs.getString("channel"), instant(rs.getTimestamp("created_at"))));
        return new FeedbackSummary(totals, latest);
    }

    private static Instant instant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
