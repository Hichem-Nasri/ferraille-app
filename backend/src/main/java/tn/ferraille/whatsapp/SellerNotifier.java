package tn.ferraille.whatsapp;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Prévient un vendeur sur WhatsApp quand un acheteur lui écrit sur le site, avec un lien court vers la conversation.
 */
@Service
public class SellerNotifier {

    public static final String TEMPLATE = "nouveau_message";
    public static final int MAX_PER_DAY = 5;

    private static final Logger log = LoggerFactory.getLogger(SellerNotifier.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbc;
    private final WhatsAppClient client;
    private final ExecutorService queue = Executors.newSingleThreadExecutor();

    public SellerNotifier(JdbcTemplate jdbc, WhatsAppClient client) {
        this.jdbc = jdbc;
        this.client = client;
    }

    /**
     * Programme l'envoi du WhatsApp au vendeur après la validation de la transaction. Un seul envoi par
     * conversation et par jour, et au plus {@link #MAX_PER_DAY} par vendeur et par jour. Ne lève jamais d'exception.
     *
     * @param sellerId le vendeur
     * @param subject  le titre de l'annonce concernée
     * @param url      le chemin de la conversation sur le site
     */
    public void notify(Long sellerId, String subject, String url) {
        if (sellerId == null || url == null || !client.enabled()) {
            return;
        }
        try {
            List<Map<String, Object>> rows = jdbc.queryForList("""
                    select full_name, role, coalesce(nullif(whatsapp, ''), phone) as number from users where id = ?""", sellerId);
            if (rows.isEmpty() || "ADMIN".equals(rows.get(0).get("role"))) {
                return;
            }
            String number = WhatsAppClient.normalize((String) rows.get(0).get("number"));
            if (number == null) {
                return;
            }
            Integer same = jdbc.queryForObject("""
                    select count(*) from seller_notifications where seller_id = ? and url = ?
                      and created_at > now() - interval '24 hours'""", Integer.class, sellerId, url);
            Integer today = jdbc.queryForObject("""
                    select count(*) from seller_notifications where seller_id = ?
                      and created_at > now() - interval '24 hours'""", Integer.class, sellerId);
            if (!allowed(same == null ? 0 : same, today == null ? 0 : today)) {
                return;
            }
            String code = newCode();
            jdbc.update("insert into seller_notifications (code, seller_id, url) values (?, ?, ?)", code, sellerId, url);
            String name = firstName((String) rows.get(0).get("full_name"));
            afterCommit(() -> queue.execute(() -> send(code, number, name, subject(subject))));
        } catch (RuntimeException e) {
            log.warn("WHATSAPP notification vendeur {} impossible : {}", sellerId, e.getMessage());
        }
    }

    /**
     * Retrouve la page de la conversation derrière un lien court.
     *
     * @param code le code du lien court
     * @return le chemin de la page, ou {@code null} si le code est inconnu
     */
    public String resolve(String code) {
        if (code == null || !code.matches("[A-Za-z0-9_-]{8,24}")) {
            return null;
        }
        List<String> urls = jdbc.queryForList("select url from seller_notifications where code = ?", String.class, code);
        return urls.isEmpty() ? null : urls.get(0);
    }

    /**
     * Indique si un nouveau WhatsApp peut partir.
     *
     * @param sameConversation envois déjà faits pour cette conversation dans les dernières 24 heures
     * @param sentToday        envois déjà faits au vendeur dans les dernières 24 heures
     * @return vrai si l'envoi est permis
     */
    public static boolean allowed(int sameConversation, int sentToday) {
        return sameConversation == 0 && sentToday < MAX_PER_DAY;
    }

    /**
     * Prépare le titre de l'annonce pour le message : une seule ligne, 60 caractères au plus.
     *
     * @param title le titre de l'annonce
     * @return le titre nettoyé
     */
    public static String subject(String title) {
        String clean = title == null ? "" : title.replaceAll("[\\s*_~`]+", " ").trim();
        if (clean.isEmpty()) {
            return "ton annonce";
        }
        return clean.length() > 60 ? clean.substring(0, 59).trim() + "…" : clean;
    }

    static String firstName(String fullName) {
        String name = fullName == null ? "" : fullName.trim().split("\\s+")[0];
        return name.isEmpty() ? "ami" : name;
    }

    static String newCode() {
        byte[] bytes = new byte[12];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private void send(String code, String number, String name, String subject) {
        try {
            WhatsAppClient.Result result = client.sendTemplate(number, TEMPLATE, List.of(name, subject), code);
            if (result.sent()) {
                jdbc.update("update seller_notifications set wa_sent_at = now() where code = ?", code);
            } else {
                String error = result.error() == null ? "échec" : result.error();
                jdbc.update("update seller_notifications set wa_error = ? where code = ?",
                        error.length() > 200 ? error.substring(0, 200) : error, code);
            }
        } catch (RuntimeException e) {
            log.warn("WHATSAPP notification {} : {}", code, e.getMessage());
        }
    }

    private static void afterCommit(Runnable task) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }
}
