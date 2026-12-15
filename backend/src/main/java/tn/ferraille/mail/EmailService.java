package tn.ferraille.mail;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Envoie par email les notifications des utilisateurs qui ont une adresse, en plus des notifications push.
 * Ne fait rien tant que les identifiants SMTP ne sont pas configurés.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JdbcTemplate jdbc;
    private final ObjectProvider<JavaMailSender> mailSender;
    private final UnsubscribeSigner signer;
    private final String publicUrl;
    private final String from;
    private final String fromName;
    private final boolean enabled;
    private final ExecutorService queue = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "email-notifications");
        t.setDaemon(true);
        return t;
    });

    public EmailService(JdbcTemplate jdbc, ObjectProvider<JavaMailSender> mailSender,
                        @Value("${spring.mail.username:}") String username,
                        @Value("${spring.mail.password:}") String password,
                        @Value("${ferraille.jwt.secret:}") String secret,
                        @Value("${ferraille.public-url:}") String publicUrl,
                        @Value("${ferraille.mail.from:notifications@ferraille-tn.com}") String from,
                        @Value("${ferraille.mail.from-name:Ferraille}") String fromName) {
        this.jdbc = jdbc;
        this.mailSender = mailSender;
        this.signer = new UnsubscribeSigner(secret);
        this.publicUrl = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
        this.from = from;
        this.fromName = fromName;
        this.enabled = !username.isBlank() && !password.isBlank();
    }

    /**
     * @return vrai si les identifiants SMTP sont configurés
     */
    public boolean enabled() {
        return enabled;
    }

    /**
     * Programme l'envoi d'une notification par email, après la validation de la transaction en cours.
     * Ne lève jamais d'exception.
     *
     * @param userId destinataire
     * @param title  titre de la notification
     * @param body   texte de la notification
     * @param url    chemin de la page concernée, par exemple /r/abc
     */
    public void notifyUser(Long userId, String title, String body, String url) {
        if (!enabled || userId == null) {
            return;
        }
        try {
            List<Map<String, Object>> rows = jdbc.queryForList("""
                    select coalesce(nullif(email, ''), notify_email) as mail, full_name, role, email_opt_out
                    from users where id = ?""", userId);
            if (rows.isEmpty()) {
                return;
            }
            Map<String, Object> user = rows.get(0);
            String mail = (String) user.get("mail");
            if ("ADMIN".equals(user.get("role")) || Boolean.TRUE.equals(user.get("email_opt_out"))
                    || !EmailRules.deliverable(mail)) {
                return;
            }
            Integer sameLink = jdbc.queryForObject("""
                    select count(*) from email_log where user_id = ? and url is not distinct from ?
                      and sent_at > now() - make_interval(hours => ?)""",
                    Integer.class, userId, url, EmailRules.SAME_LINK_HOURS);
            Integer today = jdbc.queryForObject(
                    "select count(*) from email_log where user_id = ? and sent_at > now() - interval '24 hours'",
                    Integer.class, userId);
            if (!EmailRules.canSend(sameLink != null && sameLink > 0, today == null ? 0 : today)) {
                return;
            }
            jdbc.update("insert into email_log (user_id, url) values (?, ?)", userId, url);
            String name = user.get("full_name") == null ? "" : String.valueOf(user.get("full_name")).trim().split(" ")[0];
            EmailContent.Email email = EmailContent.build(name, title, body, link(url), unsubscribeLink(userId));
            afterCommit(() -> queue.execute(() -> send(mail.trim(), email, unsubscribeLink(userId))));
        } catch (RuntimeException e) {
            log.warn("EMAIL notification impossible pour l'utilisateur {}: {}", userId, e.getMessage());
        }
    }

    /**
     * Résultat d'un envoi de récapitulatifs.
     *
     * @param sellers  vendeurs à qui un email est envoyé
     * @param requests demandes distinctes concernées
     */
    public record DigestResult(int sellers, int requests) {
    }

    /**
     * Envoie à chaque vendeur avec email un seul récapitulatif des demandes ouvertes qui lui ont été
     * transmises et auxquelles il n'a pas encore répondu. Un vendeur ne reçoit qu'un récapitulatif par 24 heures.
     *
     * @param days ancienneté maximale des demandes, en jours
     * @return le nombre de vendeurs prévenus et de demandes concernées
     */
    public DigestResult sendRequestDigests(int days) {
        if (!enabled) {
            throw new IllegalStateException("Les emails ne sont pas configurés.");
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select d.seller_id, d.token, d.request_id, r.make, r.model, r.year, r.description,
                       coalesce(nullif(u.email, ''), u.notify_email) as mail, u.full_name
                from request_dispatches d
                join part_requests r on r.id = d.request_id
                join users u on u.id = d.seller_id
                where r.status = 'OPEN' and r.created_at > now() - make_interval(days => ?)
                  and d.answer is null and u.role <> 'ADMIN' and not u.email_opt_out
                  and not exists (select 1 from email_log e where e.user_id = u.id and e.url = '/rattrapage'
                                  and e.sent_at > now() - interval '24 hours')
                order by d.seller_id, r.created_at desc""", Math.max(1, Math.min(days, 30)));
        Map<Long, List<Map<String, Object>>> bySeller = new java.util.LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            if (EmailRules.deliverable((String) row.get("mail"))) {
                bySeller.computeIfAbsent(((Number) row.get("seller_id")).longValue(), k -> new java.util.ArrayList<>()).add(row);
            }
        }
        java.util.Set<Long> requests = new java.util.HashSet<>();
        bySeller.forEach((sellerId, list) -> {
            List<EmailContent.DigestItem> items = list.stream().limit(8).map(row -> {
                requests.add(((Number) row.get("request_id")).longValue());
                Object year = row.get("year");
                String car = (row.get("make") + " " + (row.get("model") == null ? "" : row.get("model"))
                        + (year != null ? " " + year : "")).replaceAll("\\s+", " ").trim();
                String piece = String.valueOf(row.get("description")).replaceAll("\\s+", " ").trim();
                piece = piece.length() > 60 ? piece.substring(0, 59) + "…" : piece;
                return new EmailContent.DigestItem(car + " · " + piece, link("/r/" + row.get("token")));
            }).toList();
            Map<String, Object> first = list.get(0);
            String name = first.get("full_name") == null ? "" : String.valueOf(first.get("full_name")).trim().split(" ")[0];
            String mail = ((String) first.get("mail")).trim();
            jdbc.update("insert into email_log (user_id, url) values (?, '/rattrapage')", sellerId);
            EmailContent.Email email = EmailContent.digest(name, items, unsubscribeLink(sellerId));
            String unsubscribe = unsubscribeLink(sellerId);
            queue.execute(() -> {
                send(mail, email, unsubscribe);
                try {
                    Thread.sleep(400);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        });
        return new DigestResult(bySeller.size(), requests.size());
    }

    /**
     * Désinscrit un utilisateur des emails si la signature du lien est valide.
     *
     * @param userId    identifiant de l'utilisateur
     * @param signature signature du lien
     * @return vrai si la désinscription est faite
     */
    public boolean unsubscribe(Long userId, String signature) {
        if (!signer.verify(userId, signature)) {
            return false;
        }
        jdbc.update("update users set email_opt_out = true where id = ?", userId);
        return true;
    }

    private String link(String url) {
        String path = url == null || url.isBlank() ? "/" : url;
        String absolute = path.startsWith("http") ? path : publicUrl + (path.startsWith("/") ? "" : "/") + path;
        return absolute + (absolute.contains("?") ? "&" : "?") + "src=email";
    }

    private String unsubscribeLink(Long userId) {
        return publicUrl + "/api/email/desabonnement?u=" + userId + "&s=" + signer.sign(userId);
    }

    private void send(String to, EmailContent.Email email, String unsubscribe) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            return;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(from, fromName);
            helper.setTo(to);
            helper.setSubject(email.subject());
            helper.setText(email.text(), email.html());
            message.setHeader("List-Unsubscribe", "<" + unsubscribe + ">");
            sender.send(message);
        } catch (Exception e) {
            log.warn("EMAIL envoi impossible : {}", e.getMessage());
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
