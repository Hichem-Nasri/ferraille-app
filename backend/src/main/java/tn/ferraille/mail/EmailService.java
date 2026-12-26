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

    @org.springframework.beans.factory.annotation.Autowired
    private ObjectProvider<tn.ferraille.user.LoginLinkService> loginLinks;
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
     * Envoie à chaque vendeur avec email et au moins une pièce en ligne le bilan de sa semaine : vues de ses
     * pièces, contacts reçus et demandes de clients pour ses marques. Un seul bilan par vendeur tous les 6 jours.
     *
     * @return le nombre de vendeurs à qui le bilan est envoyé
     */
    public int sendWeeklyReports() {
        if (!enabled) {
            return 0;
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
                with mine as (
                    select u.id, coalesce(nullif(u.email, ''), u.notify_email) as mail, u.full_name
                    from users u
                    where u.role <> 'ADMIN' and not u.email_opt_out
                      and exists (select 1 from listings l where l.seller_id = u.id and l.status = 'ACTIVE')
                      and not exists (select 1 from email_log e where e.user_id = u.id and e.url = '/bilan-semaine'
                                      and e.sent_at > now() - interval '6 days'))
                select m.id, m.mail, m.full_name,
                       (select count(*) from listings l where l.seller_id = m.id and l.status = 'ACTIVE') as pieces,
                       (select count(*) from page_visits v
                         where v.created_at > now() - interval '7 days' and v.path like '/piece/%'
                           and split_part(v.path, '/', 3) in (select l.id::text from listings l where l.seller_id = m.id)) as views,
                       (select count(*) from contact_events c join listings l on l.id = c.listing_id
                         where l.seller_id = m.id and not c.is_test and c.created_at > now() - interval '7 days') as contacts,
                       (select count(*) from listing_favorites f join listings l on l.id = f.listing_id
                         where l.seller_id = m.id and f.created_at > now() - interval '7 days') as favorites,
                       (select count(*) from part_requests r
                         where r.created_at > now() - interval '7 days'
                           and lower(r.make) in (select lower(f.make) from listing_fits f join listings l on l.id = f.listing_id
                                                 where l.seller_id = m.id and l.status = 'ACTIVE')) as requests
                from mine m""");
        int sent = 0;
        for (Map<String, Object> row : rows) {
            String mail = (String) row.get("mail");
            if (!EmailRules.deliverable(mail)) {
                continue;
            }
            Long userId = ((Number) row.get("id")).longValue();
            WeeklyReport report = new WeeklyReport(((Number) row.get("pieces")).intValue(), ((Number) row.get("views")).intValue(),
                    ((Number) row.get("contacts")).intValue(), ((Number) row.get("requests")).intValue(),
                    ((Number) row.get("favorites")).intValue());
            jdbc.update("insert into email_log (user_id, url) values (?, '/bilan-semaine')", userId);
            String name = row.get("full_name") == null ? "" : String.valueOf(row.get("full_name")).trim().split(" ")[0];
            String unsubscribe = unsubscribeLink(userId);
            EmailContent.Email email = EmailContent.build(name, report.title(), report.body(), userLink(userId, "/mes-annonces"), unsubscribe);
            String to = mail.trim();
            queue.execute(() -> {
                send(to, email, unsubscribe);
                try {
                    Thread.sleep(400);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            sent++;
        }
        return sent;
    }

    /**
     * Chiffres de la semaine d'un vendeur et textes du bilan envoyé par email.
     *
     * @param pieces   pièces en ligne
     * @param views    vues de ses pièces sur 7 jours
     * @param contacts contacts reçus sur 7 jours
     * @param requests  demandes de clients pour ses marques sur 7 jours
     * @param favorites ajouts de ses pièces aux favoris sur 7 jours
     */
    public record WeeklyReport(int pieces, int views, int contacts, int requests, int favorites) {

        /**
         * @return le sujet de l'email
         */
        public String title() {
            return "📊 Ta semaine sur Ferraille : " + views + " vue" + (views > 1 ? "s" : "") + ", "
                    + contacts + " contact" + (contacts > 1 ? "s" : "");
        }

        /**
         * @return le texte de l'email
         */
        public String body() {
            StringBuilder b = new StringBuilder();
            b.append(pieces > 1 ? "Tes " + pieces + " pièces en ligne ont été vues " : "Ta pièce en ligne a été vue ")
                    .append(views).append(" fois cette semaine");
            b.append(contacts > 0 ? " et " + contacts + (contacts > 1 ? " clients t'ont contacté." : " client t'a contacté.") : ".");
            if (favorites > 0) {
                b.append(" ❤️ ").append(favorites > 1 ? favorites + " personnes ont mis tes pièces en favori." : "Une personne a mis une de tes pièces en favori.");
            }
            if (requests > 0) {
                b.append(" ").append(requests).append(requests > 1 ? " clients ont cherché" : " client a cherché")
                        .append(" des pièces pour tes marques : chaque nouvelle pièce publiée a des chances de trouver preneur.");
            }
            b.append(" Publie tes autres pièces et partage-les sur ton statut WhatsApp pour recevoir plus de clients.");
            return b.toString();
        }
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

    /**
     * Envoie le lien de réinitialisation du mot de passe, même à un compte désabonné, après la validation de la
     * transaction en cours. Ne lève jamais d'exception.
     *
     * @param userId compte concerné
     * @param token  jeton en clair du lien
     */
    public void sendPasswordReset(Long userId, String token) {
        if (!enabled || userId == null) {
            return;
        }
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "select coalesce(nullif(email, ''), notify_email) as mail, full_name from users where id = ?", userId);
            if (rows.isEmpty()) {
                return;
            }
            String mail = (String) rows.get(0).get("mail");
            if (!EmailRules.deliverable(mail)) {
                return;
            }
            jdbc.update("insert into email_log (user_id, url) values (?, '/mot-de-passe')", userId);
            String unsubscribe = unsubscribeLink(userId);
            EmailContent.Email email = EmailContent.passwordReset(firstName(rows.get(0).get("full_name")),
                    publicUrl + "/mot-de-passe/" + token);
            String to = mail.trim();
            afterCommit(() -> queue.execute(() -> send(to, email, unsubscribe)));
        } catch (RuntimeException e) {
            log.warn("EMAIL mot de passe impossible pour l'utilisateur {}: {}", userId, e.getMessage());
        }
    }

    /**
     * Envoie l'email de bienvenue à un nouvel inscrit, après la validation de la transaction en cours. Ne lève jamais
     * d'exception.
     *
     * @param userId le nouvel inscrit
     */
    public void sendWelcome(Long userId) {
        if (!enabled || userId == null) {
            return;
        }
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "select coalesce(nullif(email, ''), notify_email) as mail, full_name, role, email_opt_out from users where id = ?", userId);
            if (rows.isEmpty()) {
                return;
            }
            Map<String, Object> user = rows.get(0);
            String mail = (String) user.get("mail");
            if ("ADMIN".equals(user.get("role")) || Boolean.TRUE.equals(user.get("email_opt_out")) || !EmailRules.deliverable(mail)) {
                return;
            }
            jdbc.update("insert into email_log (user_id, url) values (?, '/bienvenue')", userId);
            String unsubscribe = unsubscribeLink(userId);
            EmailContent.Email email = EmailContent.welcome(firstName(user.get("full_name")), userLink(userId, "/publier"), userLink(userId, "/profil"),
                    link("/demandes"), unsubscribe);
            String to = mail.trim();
            afterCommit(() -> queue.execute(() -> send(to, email, unsubscribe)));
        } catch (RuntimeException e) {
            log.warn("EMAIL bienvenue impossible pour l'utilisateur {}: {}", userId, e.getMessage());
        }
    }

    /**
     * Envoie un rappel unique aux inscrits depuis deux à six jours qui n'ont publié aucune pièce.
     *
     * @return le nombre de rappels envoyés
     */
    public int sendFirstListingReminders() {
        if (!enabled) {
            return 0;
        }
        Integer contacts = jdbc.queryForObject(
                "select count(*) from contact_events where not is_test and created_at > now() - interval '7 days'", Integer.class);
        Integer requests = jdbc.queryForObject(
                "select count(*) from part_requests where created_at > now() - interval '7 days'", Integer.class);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select u.id, coalesce(nullif(u.email, ''), u.notify_email) as mail, u.full_name from users u
                where u.role <> 'ADMIN' and not u.email_opt_out
                  and u.created_at between now() - interval '6 days' and now() - interval '2 days'
                  and not exists (select 1 from listings l where l.seller_id = u.id)
                  and not exists (select 1 from part_requests r where r.user_id = u.id)
                  and not exists (select 1 from email_log e where e.user_id = u.id and e.url = '/premiere-piece')""");
        int sent = 0;
        for (Map<String, Object> row : rows) {
            String mail = (String) row.get("mail");
            if (!EmailRules.deliverable(mail)) {
                continue;
            }
            Long userId = ((Number) row.get("id")).longValue();
            jdbc.update("insert into email_log (user_id, url) values (?, '/premiere-piece')", userId);
            String unsubscribe = unsubscribeLink(userId);
            EmailContent.Email email = EmailContent.firstListingReminder(firstName(row.get("full_name")),
                    contacts == null ? 0 : contacts, requests == null ? 0 : requests, userLink(userId, "/publier"), unsubscribe);
            String to = mail.trim();
            queue.execute(() -> {
                send(to, email, unsubscribe);
                try {
                    Thread.sleep(400);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            sent++;
        }
        return sent;
    }

    /**
     * Envoie tout de suite à un vendeur l'email avec l'affiche et le QR code de sa page, une seule fois par vendeur.
     *
     * @param sellerId vendeur destinataire
     * @return ENVOYE, DEJA_ENVOYE, SANS_EMAIL, SANS_PIECE, DESABONNE, INTROUVABLE ou ERREUR
     */
    public String sendQrPoster(Long sellerId) {
        if (!enabled) {
            return "ERREUR";
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select coalesce(nullif(email, ''), notify_email) as mail, full_name, role, email_opt_out, city,
                       case when seller_type = 'PRO' and coalesce(trim(shop_name), '') <> '' then shop_name else full_name end as display_name,
                       (select count(*) from listings l where l.seller_id = u.id and l.status = 'ACTIVE') as pieces,
                       exists (select 1 from email_log e where e.user_id = u.id and e.url = '/affiche-qr') as already
                from users u where id = ?""", sellerId);
        if (rows.isEmpty() || "ADMIN".equals(rows.get(0).get("role"))) {
            return "INTROUVABLE";
        }
        Map<String, Object> user = rows.get(0);
        String mail = (String) user.get("mail");
        if (Boolean.TRUE.equals(user.get("already"))) {
            return "DEJA_ENVOYE";
        }
        if (Boolean.TRUE.equals(user.get("email_opt_out"))) {
            return "DESABONNE";
        }
        if (!EmailRules.deliverable(mail)) {
            return "SANS_EMAIL";
        }
        if (((Number) user.get("pieces")).intValue() == 0) {
            return "SANS_PIECE";
        }
        byte[] poster = tn.ferraille.qr.PosterRenderer.png(tn.ferraille.qr.QrMatrix.encode(qrLink(sellerId)),
                (String) user.get("display_name"), (String) user.get("city"));
        String unsubscribe = unsubscribeLink(sellerId);
        EmailContent.Email email = EmailContent.qrPoster(firstName(user.get("full_name")), link("/casse/" + sellerId), unsubscribe);
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            return "ERREUR";
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(from, fromName);
            helper.setTo(mail.trim());
            helper.setSubject(email.subject());
            helper.setText(email.text(), email.html());
            helper.addInline("affiche", new org.springframework.core.io.ByteArrayResource(poster), "image/png");
            helper.addAttachment("affiche-ferraille.png", new org.springframework.core.io.ByteArrayResource(poster), "image/png");
            message.setHeader("List-Unsubscribe", "<" + unsubscribe + ">");
            sender.send(message);
        } catch (Exception e) {
            log.warn("EMAIL affiche QR impossible pour le vendeur {}: {}", sellerId, e.getMessage());
            return "ERREUR";
        }
        jdbc.update("insert into email_log (user_id, url) values (?, '/affiche-qr')", sellerId);
        return "ENVOYE";
    }

    /**
     * Remercie un vendeur boosté par email, une seule fois par boost.
     *
     * @param sellerId vendeur boosté
     * @param days     durée du boost en jours
     * @return ENVOYE, DEJA_ENVOYE, SANS_EMAIL, DESABONNE, PAS_DE_BOOST, INTROUVABLE ou ERREUR
     */
    public String sendBoostThanks(Long sellerId, int days) {
        if (!enabled) {
            return "ERREUR";
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select coalesce(nullif(email, ''), notify_email) as mail, full_name, role, email_opt_out,
                       boost_until > now() as boosted,
                       exists (select 1 from email_log e where e.user_id = u.id and e.url = '/boost'
                               and e.created_at > now() - interval '13 days') as already
                from users u where id = ?""", sellerId);
        if (rows.isEmpty() || "ADMIN".equals(rows.get(0).get("role"))) {
            return "INTROUVABLE";
        }
        Map<String, Object> user = rows.get(0);
        String mail = (String) user.get("mail");
        if (!Boolean.TRUE.equals(user.get("boosted"))) {
            return "PAS_DE_BOOST";
        }
        if (Boolean.TRUE.equals(user.get("already"))) {
            return "DEJA_ENVOYE";
        }
        if (Boolean.TRUE.equals(user.get("email_opt_out"))) {
            return "DESABONNE";
        }
        if (!EmailRules.deliverable(mail)) {
            return "SANS_EMAIL";
        }
        String unsubscribe = unsubscribeLink(sellerId);
        EmailContent.Email email = EmailContent.boostThanks(firstName(user.get("full_name")), days,
                userLink(sellerId, "/mes-annonces"), unsubscribe);
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            return "ERREUR";
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(from, fromName);
            helper.setTo(mail.trim());
            helper.setSubject(email.subject());
            helper.setText(email.text(), email.html());
            message.setHeader("List-Unsubscribe", "<" + unsubscribe + ">");
            sender.send(message);
        } catch (Exception e) {
            log.warn("EMAIL boost impossible pour le vendeur {}: {}", sellerId, e.getMessage());
            return "ERREUR";
        }
        jdbc.update("insert into email_log (user_id, url) values (?, '/boost')", sellerId);
        return "ENVOYE";
    }

    /**
     * @param sellerId vendeur
     * @return le lien encodé dans le QR code de l'affiche du vendeur
     */
    public String qrLink(Long sellerId) {
        return publicUrl + "/casse/" + sellerId + "?src=qr-casse";
    }

    private static String firstName(Object fullName) {
        return fullName == null ? "" : String.valueOf(fullName).trim().split(" ")[0];
    }

    private String userLink(Long userId, String path) {
        tn.ferraille.user.LoginLinkService service = loginLinks == null ? null : loginLinks.getIfAvailable();
        if (service == null || userId == null) {
            return link(path);
        }
        try {
            return service.link(userId, path + (path.contains("?") ? "&" : "?") + "src=email");
        } catch (RuntimeException e) {
            log.warn("Lien de connexion impossible pour l'utilisateur {}: {}", userId, e.getMessage());
            return link(path);
        }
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
