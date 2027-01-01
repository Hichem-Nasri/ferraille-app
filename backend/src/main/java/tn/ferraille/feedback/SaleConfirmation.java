package tn.ferraille.feedback;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tn.ferraille.dispatch.DispatchService;
import tn.ferraille.push.PushService;
import tn.ferraille.whatsapp.SaleReply;
import tn.ferraille.whatsapp.WhatsAppClient;

import java.security.SecureRandom;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Confirmation des ventes par le vendeur : quand un acheteur déclare avoir acheté une pièce, le vendeur reçoit sur
 * WhatsApp le modèle {@link #TEMPLATE} avec deux boutons. S'il confirme, l'annonce passe en vendue grâce à Ferraille.
 */
@Service
public class SaleConfirmation {

    public static final String TEMPLATE = "vente_confirmation";
    private static final int MAX_PER_PASS = 20;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Logger log = LoggerFactory.getLogger(SaleConfirmation.class);

    private final JdbcTemplate jdbc;
    private final WhatsAppClient whatsApp;
    private final PushService push;

    public SaleConfirmation(JdbcTemplate jdbc, WhatsAppClient whatsApp, PushService push) {
        this.jdbc = jdbc;
        this.whatsApp = whatsApp;
        this.push = push;
    }

    /**
     * Met en attente une demande de confirmation pour une annonce, une seule fois par annonce.
     *
     * @param listingId  l'annonce achetée
     * @param feedbackId le retour de l'acheteur
     */
    public void queue(Long listingId, Long feedbackId) {
        if (listingId == null) {
            return;
        }
        jdbc.update("""
                insert into sale_confirmations (listing_id, seller_id, feedback_id, token)
                select l.id, l.seller_id, ?, ? from listings l where l.id = ? and l.status = 'ACTIVE'
                on conflict do nothing""", feedbackId, token(), listingId);
    }

    /**
     * Envoie les demandes de confirmation en attente, hors des heures calmes. S'arrête au premier échec, par exemple
     * tant que Meta n'a pas validé le modèle, pour réessayer au passage suivant.
     */
    @Scheduled(fixedDelayString = "PT15M", initialDelayString = "PT4M")
    public void run() {
        if (!whatsApp.enabled() || DispatchService.quietHour(ZonedDateTime.now(ZoneId.of("Africa/Tunis")).getHour())) {
            return;
        }
        try {
            for (Map<String, Object> row : due()) {
                if (!send(row)) {
                    break;
                }
            }
        } catch (RuntimeException e) {
            log.warn("CONFIRMATION VENTE impossible : {}", e.getMessage());
        }
    }

    /**
     * Enregistre la réponse du vendeur et prépare le message de retour.
     *
     * @param reply le bouton choisi et le jeton
     * @param from  le numéro WhatsApp qui a répondu
     * @return le texte à renvoyer au vendeur, ou {@code null} si la réponse ne correspond à aucune confirmation de ce numéro
     */
    public String answer(SaleReply reply, String from) {
        List<Map<String, Object>> found = jdbc.queryForList("""
                select c.id, c.listing_id, c.answer, l.title, coalesce(nullif(u.whatsapp, ''), u.phone) as number
                from sale_confirmations c join listings l on l.id = c.listing_id join users u on u.id = c.seller_id
                where c.token = ?""", reply.token());
        if (found.isEmpty()) {
            return null;
        }
        Map<String, Object> c = found.get(0);
        if (!from.equals(WhatsAppClient.normalize((String) c.get("number")))) {
            return null;
        }
        Long id = ((Number) c.get("id")).longValue();
        Long listingId = ((Number) c.get("listing_id")).longValue();
        String title = (String) c.get("title");
        jdbc.update("update sale_confirmations set answer = ?, answered_at = now() where id = ?", reply.sold() ? "SOLD" : "AVAILABLE", id);
        if (reply.sold()) {
            jdbc.update("update listings set status = 'SOLD', sold_via_ferraille = true, updated_at = now() where id = ? and status = 'ACTIVE'", listingId);
            push.notifyAdmins("💰 Vente confirmée par le vendeur", "#" + listingId + " " + title, "/admin");
            return "مبروك 🎉 سجّلنا اللي «" + title + "» تباعت عن طريق Ferraille، و نحّينا الإعلان.\n"
                    + "إذا عندك قطايع أخرى، انشرهم بلاش 👉 https://ferraille-tn.com/vendre\nفريق Ferraille";
        }
        push.notifyAdmins("Vente non confirmée", "#" + listingId + " " + title + " : toujours disponible selon le vendeur", "/admin");
        return "شكرا 🙏 الإعلان متاع «" + title + "» يقعد في الموقع، و الحرفاء ينجمو يكلموك.\nفريق Ferraille";
    }

    private List<Map<String, Object>> due() {
        return jdbc.queryForList("""
                select c.id, c.token, l.title, coalesce(nullif(u.whatsapp, ''), u.phone) as number
                from sale_confirmations c join listings l on l.id = c.listing_id join users u on u.id = c.seller_id
                where c.sent_at is null and c.answer is null and c.created_at > now() - interval '7 days'
                  and l.status = 'ACTIVE' and coalesce(nullif(u.whatsapp, ''), u.phone, '') <> ''
                order by c.id limit ?""", MAX_PER_PASS);
    }

    private boolean send(Map<String, Object> row) {
        Long id = ((Number) row.get("id")).longValue();
        String to = WhatsAppClient.normalize((String) row.get("number"));
        if (to == null || jdbc.update("update sale_confirmations set sent_at = now() where id = ? and sent_at is null", id) == 0) {
            return true;
        }
        String token = (String) row.get("token");
        String piece = DispatchService.templateText((String) row.get("title"), 60);
        WhatsAppClient.Result result = whatsApp.sendTemplate(to, TEMPLATE, List.of(piece),
                List.of(SaleReply.yes(token), SaleReply.no(token)), null);
        if (!result.sent()) {
            jdbc.update("update sale_confirmations set sent_at = null where id = ?", id);
            log.warn("CONFIRMATION VENTE {} : {}", id, result.error());
            return false;
        }
        jdbc.update("insert into whatsapp_messages (wa_id, direction, body) values (?, 'OUT', ?)", to, "[" + TEMPLATE + "] " + piece);
        return true;
    }

    static String token() {
        byte[] bytes = new byte[12];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
