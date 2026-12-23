package tn.ferraille.notification;

import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

/**
 * Boîte de notifications visible sur le site, dans la page Messages, pour les acheteurs comme pour les vendeurs.
 */
@Service
public class NotificationService {

    /**
     * Notification affichée dans la page Messages.
     *
     * @param id        identifiant
     * @param title     titre
     * @param body      texte
     * @param url       page à ouvrir, peut être nulle
     * @param read      vrai si l'utilisateur l'a déjà lue
     * @param createdAt date de création
     */
    public record NotificationView(Long id, String title, String body, String url, boolean read, Instant createdAt) {
    }

    private final JdbcTemplate jdbc;

    public NotificationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Indique si une notification doit être gardée dans la boîte du site. Les demandes de clients, les discussions
     * et les alertes admin ont déjà leur propre place dans le site.
     *
     * @param url page ciblée par la notification
     * @return vrai si la notification doit apparaître dans la boîte
     */
    public static boolean storable(String url) {
        if (url == null || url.isBlank()) {
            return true;
        }
        return !url.startsWith("/r/") && !url.startsWith("/discussion") && !url.startsWith("/admin");
    }

    /**
     * Ajoute une notification dans la boîte d'un utilisateur. Ne lève jamais d'exception.
     *
     * @param userId destinataire
     * @param title  titre
     * @param body   texte
     * @param url    page à ouvrir
     */
    public void add(Long userId, String title, String body, String url) {
        if (userId == null || !storable(url)) {
            return;
        }
        try {
            jdbc.update("insert into user_notifications (user_id, title, body, url) values (?, ?, ?, ?)",
                    userId, cut(title, 160), cut(body, 1000), url == null ? null : cut(url, 300));
        } catch (RuntimeException e) {
            LoggerFactory.getLogger(NotificationService.class).warn("NOTIFICATION {} : {}", userId, e.getMessage());
        }
    }

    /**
     * @param userId utilisateur connecté
     * @return ses 50 dernières notifications, les plus récentes d'abord
     */
    public List<NotificationView> list(Long userId) {
        return jdbc.query("""
                select id, title, body, url, read_at is not null as read, created_at
                from user_notifications where user_id = ? order by created_at desc limit 50""",
                (rs, i) -> new NotificationView(rs.getLong("id"), rs.getString("title"), rs.getString("body"),
                        rs.getString("url"), rs.getBoolean("read"), rs.getTimestamp("created_at").toInstant()),
                userId);
    }

    /**
     * @param userId utilisateur connecté
     * @return le nombre de notifications non lues
     */
    public long unread(Long userId) {
        Long count = jdbc.queryForObject(
                "select count(*) from user_notifications where user_id = ? and read_at is null", Long.class, userId);
        return count == null ? 0 : count;
    }

    /**
     * Chemin d'une page sans paramètres, tel qu'il est comparé à l'adresse d'une notification.
     *
     * @param url adresse ou chemin de la page
     * @return le chemin nettoyé, ou {@code null} s'il est vide ou trop long
     */
    static String pagePath(String url) {
        if (url == null || url.isBlank() || url.length() > 300) {
            return null;
        }
        String path = url.trim().split("[?#]", 2)[0];
        if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return path.startsWith("/") ? path : null;
    }

    /**
     * Indique si le chemin contient un jeton secret, ce qui permet de marquer ses notifications comme lues sans
     * connexion.
     *
     * @param path chemin nettoyé
     * @return vrai pour les pages de suivi de demande
     */
    static boolean secretPage(String path) {
        return path != null && (path.startsWith("/ma-demande/") || path.startsWith("/suivi/"));
    }

    /**
     * Marque comme lues les notifications qui mènent à la page que l'utilisateur vient d'ouvrir, qu'il y arrive par
     * la boîte du site, par WhatsApp, par e-mail ou par une notification du téléphone.
     *
     * @param userId utilisateur connecté, ou {@code null}
     * @param url    page ouverte
     * @return le nombre de notifications marquées comme lues
     */
    public int markPageRead(Long userId, String url) {
        String path = pagePath(url);
        if (path == null) {
            return 0;
        }
        if (secretPage(path)) {
            return jdbc.update("""
                    update user_notifications set read_at = now()
                    where read_at is null and rtrim(split_part(split_part(url, '?', 1), '#', 1), '/') = ?""", path);
        }
        if (userId == null) {
            return 0;
        }
        return jdbc.update("""
                update user_notifications set read_at = now()
                where read_at is null and user_id = ? and rtrim(split_part(split_part(url, '?', 1), '#', 1), '/') = ?""",
                userId, path);
    }

    /**
     * Marque une notification de l'utilisateur comme lue.
     *
     * @param userId utilisateur connecté
     * @param id     notification
     */
    public void markRead(Long userId, Long id) {
        jdbc.update("update user_notifications set read_at = now() where id = ? and user_id = ? and read_at is null", id, userId);
    }

    private static String cut(String value, int max) {
        String v = value == null ? "" : value.trim();
        return v.length() > max ? v.substring(0, max - 1) + "…" : v;
    }
}
