package tn.ferraille.qr;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.ferraille.whatsapp.WhatsAppClient;

/**
 * Envoie aux vendeurs en file leur affiche QR sur WhatsApp, avec le modèle {@link #TEMPLATE} dont l'en-tête est
 * l'image de leur affiche. Au plus 10 vendeurs par minute, de 9 h à 20 h, heure de Tunis.
 */
@Component
public class QrPosterWhatsAppJob {

    static final String TEMPLATE = "affiche_vendeur_v2";
    static final int FROM_HOUR = 9;
    static final int UNTIL_HOUR = 20;
    private static final Logger log = LoggerFactory.getLogger(QrPosterWhatsAppJob.class);

    private final JdbcTemplate jdbc;
    private final WhatsAppClient whatsApp;
    private final String publicUrl;

    public QrPosterWhatsAppJob(JdbcTemplate jdbc, WhatsAppClient whatsApp,
                               @Value("${ferraille.public-url:https://ferraille-tn.com}") String publicUrl) {
        this.jdbc = jdbc;
        this.whatsApp = whatsApp;
        this.publicUrl = publicUrl == null || publicUrl.isBlank() ? "https://ferraille-tn.com" : publicUrl.replaceAll("/+$", "");
    }

    /**
     * @param hour heure de Tunis, de 0 à 23
     * @return vrai pendant les heures où les affiches peuvent partir
     */
    static boolean sendingHour(int hour) {
        return hour >= FROM_HOUR && hour < UNTIL_HOUR;
    }

    /**
     * @param displayName le nom affiché du vendeur
     * @return le premier mot du nom pour saluer le vendeur, ou un mot neutre s'il est absent
     */
    static String greetingName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            return "صديقنا";
        }
        String first = displayName.trim().split("\\s+")[0].replaceAll("[*_~`]", "");
        return first.length() > 30 ? first.substring(0, 30) : first;
    }

    /**
     * @param sellerId l'identifiant du vendeur
     * @return la fin d'URL du bouton « Télécharger l'affiche », après https://ferraille-tn.com/api/sellers/
     */
    static String downloadButton(Long sellerId) {
        return sellerId + "/affiche.png";
    }

    /**
     * Traite les vendeurs en attente dans la file, au plus 10 par passage.
     */
    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT2M")
    public void run() {
        if (!sendingHour(ZonedDateTime.now(ZoneId.of("Africa/Tunis")).getHour())) {
            return;
        }
        List<Map<String, Object>> pending = jdbc.queryForList("""
                select q.seller_id, coalesce(nullif(u.whatsapp, ''), u.phone) as number,
                       case when u.seller_type = 'PRO' and coalesce(trim(u.shop_name), '') <> '' then u.shop_name
                            else u.full_name end as name
                from qr_poster_wa q join users u on u.id = q.seller_id
                where q.sent_at is null order by q.queued_at limit 10""");
        for (Map<String, Object> row : pending) {
            Long sellerId = ((Number) row.get("seller_id")).longValue();
            String status = send(sellerId, (String) row.get("number"), (String) row.get("name"));
            jdbc.update("update qr_poster_wa set sent_at = now(), status = ? where seller_id = ?", status, sellerId);
            try {
                Thread.sleep(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private String send(Long sellerId, String number, String name) {
        String to = WhatsAppClient.normalize(number);
        if (to == null) {
            return "SANS_NUMERO";
        }
        try {
            WhatsAppClient.Result result = whatsApp.sendImageTemplate(to, TEMPLATE,
                    publicUrl + "/api/sellers/" + sellerId + "/affiche.png", List.of(greetingName(name)),
                    downloadButton(sellerId));
            if (result.sent()) {
                jdbc.update("insert into whatsapp_messages (wa_id, direction, body) values (?, 'OUT', ?)", to,
                        "[" + TEMPLATE + "] affiche QR");
                return "ENVOYE";
            }
            log.warn("Affiche WhatsApp vendeur {} : {}", sellerId, result.error());
            String error = result.error() == null ? "" : result.error();
            return ("ERREUR " + error).substring(0, Math.min(80, ("ERREUR " + error).length()));
        } catch (RuntimeException e) {
            log.warn("Affiche WhatsApp impossible pour le vendeur {}: {}", sellerId, e.getMessage());
            return "ERREUR";
        }
    }
}
