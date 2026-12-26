package tn.ferraille.dispatch;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tn.ferraille.push.PushService;
import tn.ferraille.whatsapp.PurchaseReply;
import tn.ferraille.whatsapp.WhatsAppClient;

/**
 * Suivi des acheteurs : 24 heures après qu'un vendeur a répondu « je l'ai », l'acheteur reçoit sur WhatsApp le modèle
 * {@link #TEMPLATE} avec trois boutons. Sa réponse ferme la demande et mesure les ventes, ou la garde ouverte.
 */
@Service
public class PurchaseFollowUp {

    static final String TEMPLATE = "suivi_achat";
    static final String OUTCOME_FERRAILLE = "ACHAT_FERRAILLE";
    static final String OUTCOME_AILLEURS = "TROUVE_AILLEURS";
    static final String OUTCOME_CHERCHE = "CHERCHE";
    private static final int MAX_PER_PASS = 20;
    private static final Logger log = LoggerFactory.getLogger(PurchaseFollowUp.class);

    private final JdbcTemplate jdbc;
    private final WhatsAppClient whatsApp;
    private final PushService push;
    private final DispatchService dispatch;
    private final String publicUrl;

    public PurchaseFollowUp(JdbcTemplate jdbc, WhatsAppClient whatsApp, PushService push, DispatchService dispatch,
                            @Value("${ferraille.public-url:https://ferraille-tn.com}") String publicUrl) {
        this.jdbc = jdbc;
        this.whatsApp = whatsApp;
        this.push = push;
        this.dispatch = dispatch;
        this.publicUrl = publicUrl == null || publicUrl.isBlank() ? "https://ferraille-tn.com" : publicUrl.replaceAll("/+$", "");
    }

    /**
     * Envoie le message de suivi aux acheteurs dont la demande a reçu un « je l'ai » il y a plus de 24 heures,
     * une seule fois par demande, hors des heures calmes. S'arrête au premier échec, par exemple tant que Meta
     * n'a pas validé le modèle, pour réessayer au passage suivant.
     */
    @Scheduled(fixedDelayString = "PT30M", initialDelayString = "PT3M")
    public void run() {
        if (DispatchService.quietHour(ZonedDateTime.now(ZoneId.of("Africa/Tunis")).getHour())) {
            return;
        }
        try {
            for (Map<String, Object> row : due()) {
                if (!send(row)) {
                    break;
                }
            }
        } catch (RuntimeException e) {
            log.warn("SUIVI ACHAT impossible : {}", e.getMessage());
        }
    }

    private List<Map<String, Object>> due() {
        return jdbc.queryForList("""
                select r.id, r.buyer_token, r.make, r.model, r.description,
                       coalesce(nullif(u.whatsapp, ''), u.phone) as number,
                       (select coalesce(nullif(s.shop_name, ''), s.full_name)
                        from request_dispatches d join users s on s.id = d.seller_id
                        where d.request_id = r.id and d.answer = 'YES' order by d.answered_at limit 1) as seller_name
                from part_requests r join users u on u.id = r.user_id
                where r.status = 'OPEN' and r.buyer_followup_at is null and r.buyer_token is not null
                  and coalesce(nullif(u.whatsapp, ''), u.phone, '') <> ''
                  and exists (select 1 from request_dispatches d where d.request_id = r.id and d.answer = 'YES'
                              and d.answered_at < now() - interval '24 hours'
                              and d.answered_at > now() - interval '7 days')
                order by r.id limit ?""", MAX_PER_PASS);
    }

    private boolean send(Map<String, Object> row) {
        Long id = ((Number) row.get("id")).longValue();
        String to = WhatsAppClient.normalize((String) row.get("number"));
        if (to == null || jdbc.update("update part_requests set buyer_followup_at = now() where id = ? and buyer_followup_at is null", id) == 0) {
            return true;
        }
        String token = (String) row.get("buyer_token");
        String piece = (row.get("make") + " " + row.get("model")).trim() + " · " + row.get("description");
        String seller = row.get("seller_name") == null ? "بيّاع" : (String) row.get("seller_name");
        WhatsAppClient.Result result = whatsApp.sendTemplate(to, TEMPLATE,
                List.of(DispatchService.templateText(seller, 40), DispatchService.templateText(piece, 70)),
                List.of(PurchaseReply.payload(PurchaseReply.Outcome.FERRAILLE, token),
                        PurchaseReply.payload(PurchaseReply.Outcome.AILLEURS, token),
                        PurchaseReply.payload(PurchaseReply.Outcome.CHERCHE, token)), null);
        if (!result.sent()) {
            jdbc.update("update part_requests set buyer_followup_at = null where id = ?", id);
            log.warn("SUIVI ACHAT demande {} : {}", id, result.error());
            return false;
        }
        jdbc.update("insert into whatsapp_messages (wa_id, direction, body) values (?, 'OUT', ?)", to, "[" + TEMPLATE + "] " + piece);
        return true;
    }

    /**
     * Enregistre la réponse de l'acheteur et prépare le message de retour.
     *
     * @param reply le bouton choisi et le jeton de la demande
     * @param from  le numéro WhatsApp qui a répondu
     * @return le texte à renvoyer à l'acheteur, ou {@code null} si la réponse ne correspond à aucune demande de ce numéro
     */
    public String answer(PurchaseReply reply, String from) {
        List<Map<String, Object>> found = jdbc.queryForList("""
                select r.id, r.status, r.make, r.model, coalesce(nullif(u.whatsapp, ''), u.phone) as number
                from part_requests r join users u on u.id = r.user_id where r.buyer_token = ?""", reply.token());
        if (found.isEmpty()) {
            return null;
        }
        Map<String, Object> r = found.get(0);
        if (!from.equals(WhatsAppClient.normalize((String) r.get("number")))) {
            return null;
        }
        Long id = ((Number) r.get("id")).longValue();
        String follow = publicUrl + "/ma-demande/" + reply.token();
        String car = (r.get("make") + " " + r.get("model")).trim();
        switch (reply.outcome()) {
            case FERRAILLE -> {
                close(id, OUTCOME_FERRAILLE);
                push.notifyAdmins("💰 Achat confirmé", "Demande #" + id + " (" + car + ") : achetée chez un vendeur Ferraille", "/admin");
                return WhatsAppTexts.boughtHere(follow);
            }
            case AILLEURS -> {
                close(id, OUTCOME_AILLEURS);
                push.notifyAdmins("Demande #" + id + " : trouvée ailleurs", car, "/admin");
                return WhatsAppTexts.foundElsewhere(publicUrl + "/demandes");
            }
            default -> {
                jdbc.update("update part_requests set outcome = ?, outcome_at = now() where id = ?", OUTCOME_CHERCHE, id);
                if ("OPEN".equals(r.get("status"))) {
                    dispatch.dispatch(id);
                }
                push.notifyAdmins("Demande #" + id + " : l'acheteur cherche encore", car, "/admin");
                return WhatsAppTexts.stillLooking(follow);
            }
        }
    }

    private void close(Long id, String outcome) {
        jdbc.update("update part_requests set status = 'CLOSED', outcome = ?, outcome_at = now() where id = ?", outcome, id);
    }
}
