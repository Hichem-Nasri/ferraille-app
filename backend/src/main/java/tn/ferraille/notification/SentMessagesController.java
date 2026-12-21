package tn.ferraille.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Suivi par l'admin des messages envoyés : boîte du site et emails.
 */
@RestController
@RequiredArgsConstructor
public class SentMessagesController {

    /**
     * Message déposé dans la boîte du site d'un utilisateur.
     *
     * @param id        identifiant
     * @param recipient nom du destinataire
     * @param seller    vrai si le destinataire a au moins une annonce
     * @param title     titre
     * @param body      texte
     * @param url       page ciblée
     * @param read      vrai si le destinataire l'a lu
     * @param createdAt date d'envoi
     */
    public record SentNotification(Long id, String recipient, boolean seller, String title, String body, String url,
                                   boolean read, Instant createdAt) {
    }

    /**
     * Email envoyé à un utilisateur.
     *
     * @param id        identifiant
     * @param recipient nom du destinataire
     * @param type      nature de l'email
     * @param url       page ciblée
     * @param sentAt    date d'envoi
     */
    public record SentEmail(Long id, String recipient, String type, String url, Instant sentAt) {
    }

    /**
     * Messages envoyés et compteurs des dernières 24 heures.
     *
     * @param notifications 100 derniers messages de la boîte du site
     * @param emails        100 derniers emails
     * @param totals        compteurs
     */
    public record SentMessages(List<SentNotification> notifications, List<SentEmail> emails, Map<String, Long> totals) {
    }

    private final JdbcTemplate jdbc;

    /**
     * Classe un email selon la page qu'il cible.
     *
     * @param url page ciblée
     * @return la nature de l'email
     */
    public static String emailType(String url) {
        if (url == null) {
            return "Autre";
        }
        if (url.equals("/rattrapage")) {
            return "Récapitulatif des demandes";
        }
        if (url.startsWith("/r/")) {
            return "Demande de client";
        }
        if (url.startsWith("/demande-piste/")) {
            return "Piste pour l'acheteur";
        }
        if (url.startsWith("/piece/")) {
            return "Annonce";
        }
        if (url.startsWith("/suivi/")) {
            return "Suivi de vente";
        }
        if (url.equals("/demandes")) {
            return "Réponse d'un vendeur";
        }
        if (url.startsWith("/discussion") || url.startsWith("/messages")) {
            return "Message";
        }
        return "Autre";
    }

    /**
     * @return les messages envoyés récemment
     */
    @GetMapping("/api/admin/envois")
    public SentMessages sent() {
        List<SentNotification> notifications = jdbc.query("""
                select n.id, coalesce(nullif(u.shop_name, ''), u.full_name) as recipient,
                       exists (select 1 from listings l where l.seller_id = u.id) as seller,
                       n.title, n.body, n.url, n.read_at is not null as read, n.created_at
                from user_notifications n join users u on u.id = n.user_id
                order by n.created_at desc limit 100""",
                (rs, i) -> new SentNotification(rs.getLong("id"), rs.getString("recipient"), rs.getBoolean("seller"),
                        rs.getString("title"), rs.getString("body"), rs.getString("url"), rs.getBoolean("read"),
                        rs.getTimestamp("created_at").toInstant()));
        List<SentEmail> emails = jdbc.query("""
                select e.id, coalesce(nullif(u.shop_name, ''), u.full_name) as recipient, e.url, e.sent_at
                from email_log e join users u on u.id = e.user_id
                order by e.sent_at desc limit 100""",
                (rs, i) -> new SentEmail(rs.getLong("id"), rs.getString("recipient"), emailType(rs.getString("url")),
                        rs.getString("url"), rs.getTimestamp("sent_at").toInstant()));
        Map<String, Long> totals = jdbc.queryForMap("""
                select (select count(*) from user_notifications where created_at > now() - interval '24 hours') as notifications,
                       (select count(*) from user_notifications where created_at > now() - interval '24 hours' and read_at is not null) as lus,
                       (select count(*) from email_log where sent_at > now() - interval '24 hours') as emails,
                       (select count(*) from users where email_opt_out) as desinscrits,
                       (select count(*) from conversations c where not c.is_test and c.status = 'OPEN' and c.last_author = 'BUYER'
                          and c.last_message_at > now() - interval '14 days') as sans_reponse,
                       (select count(*) from seller_notifications where wa_sent_at > now() - interval '24 hours') as whatsapp""")
                .entrySet().stream().collect(java.util.stream.Collectors.toMap(Map.Entry::getKey,
                        e -> ((Number) e.getValue()).longValue()));
        return new SentMessages(notifications, emails, totals);
    }
}
