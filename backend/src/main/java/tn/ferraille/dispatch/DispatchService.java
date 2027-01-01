package tn.ferraille.dispatch;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.ferraille.common.ApiException;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class DispatchService {

    private static final int MAX_SELLERS = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    public record RequestSummary(Long id, String make, String model, Integer year, String category,
                                 String description, String city, String status, Instant createdAt, String photoUrl,
                                 String vin) {
    }

    public record DispatchView(String token, String sellerName, RequestSummary request, String answer,
                               BigDecimal price, String note, BuyerContact buyer) {
    }

    public record BuyerContact(String name, String whatsapp, String phone) {
    }

    public record AnswerRequest(boolean available,
                                @DecimalMin("0.000") @DecimalMax("999999.000") BigDecimal price,
                                @Size(max = 300) String note) {
    }

    public record Offer(Long sellerId, String sellerName, String city, boolean verified, String whatsapp,
                        String phone, BigDecimal price, String note, Instant answeredAt) {
    }

    public record QueueItem(Long dispatchId, Long requestId, String requestTitle, String requestCity,
                            Instant requestedAt, Long sellerId, String sellerName, String sellerWhatsapp,
                            String sellerPhone, String link) {
    }

    public record AnswerItem(Long requestId, String requestTitle, String sellerName, String sellerWhatsapp,
                             BigDecimal price, String note, Instant answeredAt, String buyerName,
                             String buyerWhatsapp, String buyerPhone) {
    }

    public record AdminDispatch(List<QueueItem> queue, List<AnswerItem> answers, Map<String, Object> totals) {
    }

    public record TrackedSeller(String name, String channel, Instant sentAt, Instant seenAt, String answer,
                                BigDecimal price, Instant answeredAt, Instant whatsAppAt, String whatsAppError) {
    }

    public record TrackedRequest(Long id, String title, String buyerName, Instant createdAt, int sent, int seen,
                                 int yes, int no, int waiting, List<TrackedSeller> sellers) {
    }

    public record Invite(Long sellerId, String name, String whatsapp, int openRequests, String requestTitle,
                         String link, Instant invitedAt) {
    }

    public record SellerRequest(String token, String title, String city, Instant createdAt, String answer) {
    }

    private final JdbcTemplate jdbc;
    private final String publicUrl;
    private final tn.ferraille.push.PushService push;
    private final tn.ferraille.whatsapp.WhatsAppClient whatsApp;
    private final String whatsAppTemplate;
    private final java.util.concurrent.ExecutorService whatsAppQueue = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "whatsapp-dispatch");
        t.setDaemon(true);
        return t;
    });

    static final int MIN_TARGETED = 8;
    static final int MAX_WHATSAPP_PER_DAY = 2;
    static final int MAX_WHATSAPP_PER_DAY_NEW = 1;
    static final int MAX_IGNORED_IN_A_ROW = 3;
    static final int QUIET_FROM = 21;
    static final int QUIET_UNTIL = 8;
    static final String BUYER_TEMPLATE = "piece_trouvee";

    static final int MIN_LISTINGS_PARTICULIER = 3;

    private static final String SELLERS_SQL = """
            select u.id from users u
            where u.role <> 'ADMIN' and u.id <> ?
              and not u.requests_paused
              and coalesce(u.email, '') not like '%%%%@demo.ferraille.tn'
              and u.full_name <> 'Compte supprimé'
              and (coalesce(u.whatsapp, '') <> '' or coalesce(u.phone, '') <> '')
              and (u.seller_type = 'PRO'
                   or (select count(*) from listings l where l.seller_id = u.id and l.status = 'ACTIVE') >= %d
                   or exists (select 1 from request_dispatches y where y.seller_id = u.id and y.answer = 'YES'))
              and (%%s)
            order by
              case when lower(coalesce(u.makes, '')) like ? then 0
                   when exists (select 1 from listings l join listing_fits f on f.listing_id = l.id
                                where l.seller_id = u.id and l.status = 'ACTIVE' and lower(f.make) = ?) then 1
                   else 2 end,
              (select count(*) from request_dispatches x
               where x.seller_id = u.id and x.answer in ('YES', 'NO')
                 and x.answered_at > now() - interval '60 days') desc,
              (select count(*) from listings l where l.seller_id = u.id and l.status = 'ACTIVE') desc
            limit ?""".formatted(MIN_LISTINGS_PARTICULIER);

    public DispatchService(JdbcTemplate jdbc, @Value("${ferraille.public-url:}") String publicUrl,
                           tn.ferraille.push.PushService push, tn.ferraille.whatsapp.WhatsAppClient whatsApp,
                           @Value("${ferraille.whatsapp.template:nouvelle_demande}") String whatsAppTemplate) {
        this.jdbc = jdbc;
        this.push = push;
        this.whatsApp = whatsApp;
        this.whatsAppTemplate = whatsAppTemplate;
        this.publicUrl = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
    }

    private tn.ferraille.match.RequestMatchService matches;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setMatches(tn.ferraille.match.RequestMatchService matches) {
        this.matches = matches;
    }

    @Transactional
    /**
     * Envoie une demande aux vendeurs les plus susceptibles d'avoir la pièce : ceux qui travaillent sur la marque
     * ou en ont des annonces. Les autres casses ne sont ajoutées que s'il y a moins de {@link #MIN_TARGETED}
     * vendeurs ciblés. Les vendeurs qui ont mis les demandes en pause sont exclus.
     *
     * @param requestId la demande
     * @return le nombre de nouveaux vendeurs prévenus
     */
    public int dispatch(Long requestId) {
        if (matches != null) {
            try {
                matches.matchRequest(requestId);
            } catch (RuntimeException e) {
                org.slf4j.LoggerFactory.getLogger(DispatchService.class).warn("Rapprochement de la demande {} : {}", requestId, e.getMessage());
            }
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select user_id, make from part_requests where id = ?", requestId);
        if (rows.isEmpty()) {
            return 0;
        }
        Long requesterId = ((Number) rows.get(0).get("user_id")).longValue();
        String make = ((String) rows.get(0).get("make")).toLowerCase(Locale.ROOT).trim();
        List<Long> sellers = new java.util.ArrayList<>(jdbc.queryForList(SELLERS_SQL.formatted("""
                    lower(coalesce(u.makes, '')) like ?
                    or exists (select 1 from listings l join listing_fits f on f.listing_id = l.id
                               where l.seller_id = u.id and l.status = 'ACTIVE' and lower(f.make) = ?)"""),
                Long.class, requesterId, "%" + make + "%", make, "%" + make + "%", make, MAX_SELLERS));
        if (sellers.size() < MIN_TARGETED) {
            for (Long id : jdbc.queryForList(SELLERS_SQL.formatted("u.seller_type = 'PRO'"),
                    Long.class, requesterId, "%" + make + "%", make, MAX_SELLERS)) {
                if (sellers.size() >= MAX_SELLERS) {
                    break;
                }
                if (!sellers.contains(id)) {
                    sellers.add(id);
                }
            }
        }
        Long before = jdbc.queryForObject("select count(*) from request_dispatches where request_id = ?", Long.class, requestId);
        int created = 0;
        List<Long> fresh = new java.util.ArrayList<>();
        for (Long sellerId : sellers) {
            int inserted = jdbc.update("""
                    insert into request_dispatches (request_id, seller_id, token) values (?, ?, ?)
                    on conflict (request_id, seller_id) do nothing""", requestId, sellerId, newToken());
            created += inserted;
            if (inserted > 0) {
                fresh.add(sellerId);
            }
        }
        markReachableInApp(requestId, fresh);
        notifyNewRequest(requestId, fresh, before == null || before == 0);
        sendWhatsAppAfterCommit(requestId, fresh);
        return created;
    }

    private void markReachableInApp(Long requestId, List<Long> sellers) {
        if (sellers.isEmpty()) {
            return;
        }
        String ids = sellers.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
        jdbc.update("""
                update request_dispatches d set sent_at = now()
                from users u
                where u.id = d.seller_id and d.request_id = ? and d.sent_at is null
                  and d.seller_id in (%s)
                  and (u.email is not null or u.password_hash is not null or u.facebook_id is not null
                       or exists (select 1 from push_subscriptions p where p.user_id = u.id))""".formatted(ids),
                requestId);
    }

    /**
     * Liste les demandes de clients envoyées à un vendeur, visibles dans sa messagerie.
     *
     * @param sellerId le vendeur connecté
     * @return les demandes des 30 derniers jours, les plus récentes d'abord
     */
    public List<SellerRequest> forSeller(Long sellerId) {
        return jdbc.query("""
                select d.token, d.answer, r.make, r.model, r.year, r.description, r.city, r.created_at
                from request_dispatches d join part_requests r on r.id = d.request_id
                where d.seller_id = ? and r.status = 'OPEN' and r.created_at > now() - interval '30 days'
                  and d.answer is distinct from 'SKIP'
                order by (d.answer is null) desc, r.created_at desc
                limit 50""",
                (rs, i) -> new SellerRequest(rs.getString("token"), title(rs), rs.getString("city"),
                        instant(rs.getTimestamp("created_at")), rs.getString("answer")),
                sellerId);
    }

    /**
     * Compte les demandes de clients auxquelles le vendeur n'a pas encore répondu.
     *
     * @param sellerId le vendeur connecté
     * @return le nombre de demandes en attente de réponse
     */
    public long pendingForSeller(Long sellerId) {
        Long count = jdbc.queryForObject("""
                select count(*) from request_dispatches d join part_requests r on r.id = d.request_id
                where d.seller_id = ? and d.answer is null and r.status = 'OPEN'
                  and r.created_at > now() - interval '30 days'""", Long.class, sellerId);
        return count == null ? 0 : count;
    }

    private void sendWhatsAppAfterCommit(Long requestId, List<Long> sellers) {
        if (!whatsApp.enabled() || sellers.isEmpty()) {
            return;
        }
        List<Long> targets = List.copyOf(sellers);
        Runnable task = () -> whatsAppQueue.execute(() -> sendWhatsApp(requestId, targets));
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            task.run();
                        }
                    });
        } else {
            task.run();
        }
    }

    /**
     * Envoie par WhatsApp les demandes ouvertes des 3 derniers jours aux vendeurs déjà prévenus
     * par la messagerie mais pas encore par WhatsApp, par exemple juste après l'activation de l'API.
     */
    public void catchUpWhatsApp() {
        if (!whatsApp.enabled()) {
            return;
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select d.request_id, d.seller_id from request_dispatches d
                join part_requests r on r.id = d.request_id
                where r.status = 'OPEN' and r.created_at > now() - interval '3 days'
                  and d.wa_sent_at is null and d.wa_error is null and d.answer is null
                order by d.request_id""");
        Map<Long, List<Long>> byRequest = new java.util.LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            byRequest.computeIfAbsent(((Number) row.get("request_id")).longValue(), k -> new java.util.ArrayList<>())
                    .add(((Number) row.get("seller_id")).longValue());
        }
        byRequest.forEach((requestId, sellers) -> whatsAppQueue.execute(() -> sendWhatsApp(requestId, sellers)));
    }

    private void sendWhatsApp(Long requestId, List<Long> sellers) {
        try {
            if (quietHour(java.time.ZonedDateTime.now(java.time.ZoneId.of("Africa/Tunis")).getHour())) {
                return;
            }
            List<Map<String, Object>> rows = jdbc.queryForList("""
                    select d.id, d.token, d.seller_id, coalesce(nullif(u.shop_name, ''), u.full_name) as seller_name,
                           coalesce(nullif(u.whatsapp, ''), u.phone) as number,
                           r.make, r.model, r.year, r.description, r.city, r.vin,
                           exists (select 1 from request_dispatches y where y.seller_id = u.id and y.answer = 'YES') as proven,
                           (exists (select 1 from listings l join listing_fits f on f.listing_id = l.id
                                    where l.seller_id = u.id and l.status = 'ACTIVE' and lower(trim(f.make)) = lower(trim(r.make)))
                            and exists (select 1 from listings l where l.seller_id = u.id
                                        and l.created_at > now() - interval '30 days')) as same_make,
                           (select count(*) from (select z.answer from request_dispatches z
                                                  where z.seller_id = u.id and z.wa_sent_at is not null
                                                    and z.wa_sent_at < now() - interval '24 hours'
                                                  order by z.wa_sent_at desc limit 3) last3
                            where last3.answer is null) as ignored
                    from request_dispatches d
                    join users u on u.id = d.seller_id
                    join part_requests r on r.id = d.request_id
                    where d.request_id = ? and d.wa_sent_at is null and d.answer is null and r.status = 'OPEN'
                      and not u.requests_paused""",
                    requestId);
            for (Map<String, Object> row : rows) {
                Long sellerId = ((Number) row.get("seller_id")).longValue();
                if (!sellers.contains(sellerId)) {
                    continue;
                }
                boolean proven = Boolean.TRUE.equals(row.get("proven"));
                if (!whatsAppAllowed(proven, Boolean.TRUE.equals(row.get("same_make")),
                        ((Number) row.get("ignored")).intValue())) {
                    continue;
                }
                Long dispatchId = ((Number) row.get("id")).longValue();
                String number = tn.ferraille.whatsapp.WhatsAppClient.normalize((String) row.get("number"));
                if (number == null) {
                    jdbc.update("update request_dispatches set wa_error = 'numéro absent ou invalide' where id = ?", dispatchId);
                    continue;
                }
                Integer today = jdbc.queryForObject("""
                        select count(*) from request_dispatches
                        where seller_id = ? and wa_sent_at > now() - interval '24 hours'""", Integer.class, sellerId);
                int limit = dailyLimit(proven);
                if (today != null && today >= limit) {
                    jdbc.update("update request_dispatches set wa_error = ? where id = ?",
                            "limite de " + limit + " WhatsApp par jour atteinte", dispatchId);
                    continue;
                }
                Object year = row.get("year");
                String car = (row.get("make") + " " + row.get("model") + (year != null ? " " + year : "")).trim();
                String piece = String.valueOf(row.get("description")).replaceAll("\\s+", " ").trim()
                        + (row.get("vin") != null ? " · VIN " + row.get("vin") : "");
                String city = row.get("city") == null || String.valueOf(row.get("city")).isBlank() ? "Tunisie" : String.valueOf(row.get("city"));
                String name = row.get("seller_name") == null ? "" : String.valueOf(row.get("seller_name")).trim().split(" ")[0];
                tn.ferraille.whatsapp.WhatsAppClient.Result result = whatsApp.sendTemplate(number, whatsAppTemplate,
                        List.of(name.isEmpty() ? "ami" : name, car + " : " + piece, city),
                        List.of(tn.ferraille.whatsapp.ButtonReply.yes(String.valueOf(row.get("token"))),
                                tn.ferraille.whatsapp.ButtonReply.no(String.valueOf(row.get("token")))),
                        String.valueOf(row.get("token")));
                if (result.sent()) {
                    jdbc.update("""
                            update request_dispatches set wa_sent_at = now(), sent_at = coalesce(sent_at, now()), wa_error = null
                            where id = ?""", dispatchId);
                } else if (!retryable(result.error())) {
                    String error = result.error() == null ? "échec" : result.error();
                    jdbc.update("update request_dispatches set wa_error = ? where id = ?",
                            error.length() > 200 ? error.substring(0, 200) : error, dispatchId);
                }
                Thread.sleep(300);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(DispatchService.class).warn("WHATSAPP demande {} : {}", requestId, e.getMessage());
        }
    }

    /**
     * @param hour heure de Tunis, de 0 à 23
     * @return vrai pendant les heures où aucune demande n'est envoyée sur WhatsApp, de 21 h à 8 h
     */
    public static boolean quietHour(int hour) {
        return hour >= QUIET_FROM || hour < QUIET_UNTIL;
    }

    /**
     * @param proven vrai si le vendeur a déjà répondu « je l'ai » à une demande
     * @return le nombre maximal de demandes envoyées à ce vendeur sur WhatsApp en 24 heures
     */
    static int dailyLimit(boolean proven) {
        return proven ? MAX_WHATSAPP_PER_DAY : MAX_WHATSAPP_PER_DAY_NEW;
    }

    /**
     * Décide si une demande peut partir sur WhatsApp vers un vendeur.
     *
     * @param proven   vrai si le vendeur a déjà répondu « je l'ai » à une demande
     * @param sameMake vrai s'il a une annonce active de la marque demandée et a publié dans les 30 derniers jours
     * @param ignored  nombre de demandes sans réponse parmi ses 3 derniers WhatsApp de plus de 24 heures
     * @return vrai si le WhatsApp peut être envoyé
     */
    static boolean whatsAppAllowed(boolean proven, boolean sameMake, int ignored) {
        return (proven || sameMake) && ignored < MAX_IGNORED_IN_A_ROW;
    }

    /**
     * Indique si un refus de WhatsApp est passager : modèle pas encore approuvé ou en pause, paiement,
     * limite de débit ou coupure réseau. L'envoi est alors retenté au prochain passage.
     *
     * @param error le message d'erreur renvoyé à l'envoi
     * @return {@code true} si l'envoi doit être retenté plus tard
     */
    static boolean retryable(String error) {
        if (error == null) {
            return false;
        }
        return error.startsWith("réseau") || error.startsWith("non configuré")
                || java.util.List.of("132001", "132015", "132016", "131042", "130429", "131056", "131000", "HTTP 5")
                        .stream().anyMatch(error::contains);
    }

    private void notifyNewRequest(Long requestId, List<Long> sellers, boolean firstTime) {
        try {
            Map<String, Object> r = jdbc.queryForMap(
                    "select make, model, description from part_requests where id = ?", requestId);
            String car = (r.get("make") + " " + r.get("model")).trim();
            String piece = String.valueOf(r.get("description")).replaceAll("\\s+", " ").trim();
            String body = car + " · " + (piece.length() > 90 ? piece.substring(0, 89) + "…" : piece);
            if (firstTime) {
                push.notifyAdmins("🆕 Nouvelle demande de pièce", body, "/admin");
            }
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "select seller_id, token from request_dispatches where request_id = ? and answered_at is null", requestId);
            for (Map<String, Object> row : rows) {
                if (!sellers.contains(((Number) row.get("seller_id")).longValue())) {
                    continue;
                }
                push.notifyUser(((Number) row.get("seller_id")).longValue(),
                        "🔧 Un client cherche une pièce", body + " — Tu l'as ?", "/r/" + row.get("token"), firstTime);
            }
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(DispatchService.class).warn("PUSH demande {} : {}", requestId, e.getMessage());
        }
    }

    @Transactional
    public DispatchView view(String token) {
        Map<String, Object> d = find(token);
        jdbc.update("update request_dispatches set seen_at = coalesce(seen_at, now()) where token = ?", token);
        RequestSummary request = summary(((Number) d.get("request_id")).longValue());
        boolean yes = "YES".equals(d.get("answer"));
        return new DispatchView(token, (String) d.get("seller_name"), request, (String) d.get("answer"),
                (BigDecimal) d.get("price"), (String) d.get("note"), yes ? buyer(request.id()) : null);
    }

    @Transactional
    public DispatchView answer(String token, AnswerRequest body) {
        Map<String, Object> d = find(token);
        Long requestId = ((Number) d.get("request_id")).longValue();
        String status = jdbc.queryForObject("select status from part_requests where id = ?", String.class, requestId);
        if (!"OPEN".equals(status)) {
            throw ApiException.badRequest("Cette demande est déjà fermée.");
        }
        boolean wasYes = "YES".equals(d.get("answer"));
        String answer = body.available() ? "YES" : "NO";
        if (body.available() && !wasYes) {
            Long sellerId = ((Number) d.get("seller_id")).longValue();
            Integer recentYes = jdbc.queryForObject("""
                    select count(*) from request_dispatches
                    where seller_id = ? and token <> ? and answer = 'YES' and answered_at > now() - interval '2 hours'""",
                    Integer.class, sellerId, token);
            Integer doubts = jdbc.queryForObject(
                    "select count(*) from request_dispatches where seller_id = ? and answer = 'DOUTE'", Integer.class, sellerId);
            if (doubtful(recentYes == null ? 0 : recentYes, doubts == null ? 0 : doubts)) {
                answer = "DOUTE";
            }
        }
        jdbc.update("""
                update request_dispatches set answer = ?, price = ?, note = ?, answered_at = now(),
                       sent_at = coalesce(sent_at, now())
                where token = ?""",
                answer, body.available() ? body.price() : null,
                body.available() && body.note() != null && !body.note().isBlank() ? body.note().trim() : null, token);
        if ("YES".equals(answer) && !wasYes) {
            notifyBuyer(requestId, token, body.price());
        } else if ("DOUTE".equals(answer)) {
            push.notifyAdmins("⚠️ Réponse « je l'ai » à vérifier",
                    d.get("seller_name") + " répond « je l'ai » à beaucoup de demandes : réponse mise de côté.", "/admin");
        }
        return view(token);
    }

    /**
     * Indique si un « je l'ai » doit être mis de côté avant d'être montré à l'acheteur : le vendeur a déjà répondu
     * « je l'ai » à beaucoup de demandes en peu de temps, ou certaines de ses réponses sont déjà en doute.
     *
     * @param recentYes « je l'ai » donnés par ce vendeur dans les deux dernières heures
     * @param doubts    réponses de ce vendeur déjà mises en doute
     * @return vrai si la réponse doit attendre une vérification
     */
    static boolean doubtful(int recentYes, int doubts) {
        return recentYes >= 3 || doubts > 0;
    }

    private void notifyBuyer(Long requestId, String token, BigDecimal price) {
        try {
            Map<String, Object> s = jdbc.queryForMap("""
                    select coalesce(nullif(u.shop_name, ''), u.full_name) as seller_name,
                           coalesce(nullif(u.whatsapp, ''), u.phone) as seller_number
                    from request_dispatches d join users u on u.id = d.seller_id where d.token = ?""", token);
            String sellerName = (String) s.get("seller_name");
            Map<String, Object> r = jdbc.queryForMap(
                    "select user_id, make, model, description from part_requests where id = ?", requestId);
            String piece = (r.get("make") + " " + r.get("model")).trim() + " · "
                    + String.valueOf(r.get("description")).replaceAll("\\s+", " ").trim();
            String who = sellerName == null || sellerName.isBlank() ? "Un vendeur" : sellerName.trim();
            String body = who + " a ta pièce" + (price != null ? " (" + price.stripTrailingZeros().toPlainString() + " DT)" : "")
                    + " : " + (piece.length() > 90 ? piece.substring(0, 89) + "…" : piece) + ". Contacte-le vite !";
            if (r.get("user_id") != null) {
                push.notifyUser(((Number) r.get("user_id")).longValue(), "✅ Un vendeur a ta pièce",
                        body.replace("Contacte-le vite !", "Vois qui l'a et contacte-le depuis Ferraille."), followPath(requestId));
            }
            push.notifyAdmins("✅ Réponse vendeur : oui", body, "/admin");
            whatsAppBuyer(requestId, who, piece, price, (String) s.get("seller_number"));
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(DispatchService.class).warn("ACHETEUR demande {} : {}", requestId, e.getMessage());
        }
    }

    /**
     * Au démarrage, prévient sur WhatsApp les acheteurs dont la demande a reçu un « je l'ai » ces trois derniers jours
     * sans qu'ils aient reçu le message « pièce trouvée ». Un seul envoi par demande : la date d'envoi est enregistrée.
     */
    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void catchUpFoundParts() {
        try {
            List<Map<String, Object>> rows = jdbc.queryForList("""
                    select distinct on (r.id) r.id as request_id, r.make, r.model, r.description, d.price,
                           coalesce(nullif(u.shop_name, ''), u.full_name) as seller_name,
                           coalesce(nullif(u.whatsapp, ''), u.phone) as seller_number
                    from part_requests r
                    join request_dispatches d on d.request_id = r.id and d.answer = 'YES'
                    join users u on u.id = d.seller_id
                    where d.answered_at > now() - interval '3 days' and r.buyer_wa_at is null and r.buyer_token is not null
                    order by r.id, d.answered_at""");
            for (Map<String, Object> row : rows) {
                String piece = (row.get("make") + " " + row.get("model")).trim() + " · "
                        + String.valueOf(row.get("description")).replaceAll("\\s+", " ").trim();
                String name = (String) row.get("seller_name");
                String who = name == null || name.isBlank() ? "Un vendeur" : name.trim();
                whatsAppBuyer(((Number) row.get("request_id")).longValue(), who, piece,
                        (BigDecimal) row.get("price"), (String) row.get("seller_number"));
            }
            org.slf4j.LoggerFactory.getLogger(DispatchService.class).info("RATTRAPAGE pièce trouvée : {} demande(s)", rows.size());
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(DispatchService.class).warn("RATTRAPAGE pièce trouvée impossible : {}", e.getMessage());
        }
    }

    /**
     * Répond à l'acheteur qui écrit sur WhatsApp après avoir reçu le message « pièce trouvée » : lui envoie le nom,
     * la ville et le lien WhatsApp des vendeurs qui ont sa pièce. Un seul envoi par demande.
     *
     * @param waId le numéro WhatsApp de l'acheteur
     * @return le texte à lui envoyer, ou {@code null} s'il n'attend pas de vendeur
     */
    public String sellersForBuyer(String waId) {
        List<Map<String, Object>> requests = jdbc.queryForList("""
                select r.id, r.make, r.model, r.description, u.whatsapp, u.phone
                from part_requests r join users u on u.id = r.user_id
                where r.buyer_wa_at > now() - interval '7 days' and r.buyer_sellers_wa_at is null
                order by r.buyer_wa_at desc""");
        for (Map<String, Object> request : requests) {
            String whatsappNumber = (String) request.get("whatsapp");
            String number = tn.ferraille.whatsapp.WhatsAppClient.normalize(
                    whatsappNumber != null && !whatsappNumber.isBlank() ? whatsappNumber : (String) request.get("phone"));
            if (number == null || !number.equals(waId)) {
                continue;
            }
            Long requestId = ((Number) request.get("id")).longValue();
            List<WhatsAppTexts.Seller> sellers = jdbc.query("""
                    select coalesce(nullif(u.shop_name, ''), u.full_name) as name, u.city, d.price,
                           coalesce(nullif(u.whatsapp, ''), u.phone) as number
                    from request_dispatches d join users u on u.id = d.seller_id
                    where d.request_id = ? and d.answer = 'YES'
                    order by d.answered_at limit 3""",
                    (rs, i) -> new WhatsAppTexts.Seller(rs.getString("name"), rs.getString("city"),
                            rs.getBigDecimal("price"), tn.ferraille.whatsapp.WhatsAppClient.normalize(rs.getString("number"))),
                    requestId).stream().filter(s -> s.number() != null && s.name() != null).toList();
            if (sellers.isEmpty()) {
                continue;
            }
            int claimed = jdbc.update(
                    "update part_requests set buyer_sellers_wa_at = now() where id = ? and buyer_sellers_wa_at is null", requestId);
            if (claimed == 0) {
                return null;
            }
            String piece = (request.get("make") + " " + request.get("model")).trim() + " · "
                    + String.valueOf(request.get("description")).replaceAll("\\s+", " ").trim();
            return WhatsAppTexts.sellersFound(templateText(piece, 90), sellers);
        }
        return null;
    }

    private String followPath(Long requestId) {
        List<String> tokens = jdbc.queryForList(
                "select buyer_token from part_requests where id = ? and buyer_token is not null", String.class, requestId);
        return tokens.isEmpty() ? "/demandes" : "/ma-demande/" + tokens.get(0);
    }

    private void whatsAppBuyer(Long requestId, String sellerName, String piece, BigDecimal price, String sellerNumber) {
        BuyerContact buyer = buyer(requestId);
        String to = tn.ferraille.whatsapp.WhatsAppClient.normalize(
                buyer.whatsapp() != null && !buyer.whatsapp().isBlank() ? buyer.whatsapp() : buyer.phone());
        String seller = tn.ferraille.whatsapp.WhatsAppClient.normalize(sellerNumber);
        if (to == null || seller == null || !whatsApp.enabled()) {
            return;
        }
        Integer open = jdbc.queryForObject("""
                select count(*) from whatsapp_messages
                where wa_id = ? and direction = 'IN' and created_at > now() - interval '23 hours'""", Integer.class, to);
        if (open == null || open == 0) {
            whatsAppBuyerTemplate(requestId, to, sellerName, piece);
            return;
        }
        String text = WhatsAppTexts.buyerMatch(sellerName, piece, price, publicUrl + followPath(requestId));
        if (whatsApp.sendText(to, text).sent()) {
            jdbc.update("insert into whatsapp_messages (wa_id, direction, body) values (?, 'OUT', ?)", to, text);
        }
    }

    /**
     * Prévient l'acheteur hors de la fenêtre de 24 heures de WhatsApp avec le modèle validé {@link #BUYER_TEMPLATE},
     * au plus une fois par demande et par jour.
     */
    private void whatsAppBuyerTemplate(Long requestId, String to, String sellerName, String piece) {
        List<String> tokens = jdbc.queryForList("""
                update part_requests set buyer_wa_at = now()
                where id = ? and buyer_token is not null and (buyer_wa_at is null or buyer_wa_at < now() - interval '24 hours')
                returning buyer_token""", String.class, requestId);
        if (tokens.isEmpty()) {
            return;
        }
        tn.ferraille.whatsapp.WhatsAppClient.Result result = whatsApp.sendTemplate(to, BUYER_TEMPLATE,
                List.of(templateText(sellerName, 40), templateText(piece, 70)), tokens.get(0));
        if (result.sent()) {
            jdbc.update("insert into whatsapp_messages (wa_id, direction, body) values (?, 'OUT', ?)", to,
                    "[" + BUYER_TEMPLATE + "] " + piece);
        } else {
            jdbc.update("update part_requests set buyer_wa_at = null where id = ?", requestId);
            org.slf4j.LoggerFactory.getLogger(DispatchService.class).warn("ACHETEUR modèle demande {} : {}", requestId, result.error());
        }
    }

    /**
     * Prépare un texte pour une variable de modèle WhatsApp : une seule ligne, sans mise en forme, raccourci.
     *
     * @param text le texte d'origine
     * @param max  la longueur maximale
     * @return le texte nettoyé
     */
    public static String templateText(String text, int max) {
        String clean = text == null ? "" : text.replaceAll("[\\s*_~`]+", " ").trim();
        if (clean.isEmpty()) {
            return "…";
        }
        return clean.length() > max ? clean.substring(0, max - 1).trim() + "…" : clean;
    }

    /**
     * Enregistre la réponse d'un vendeur donnée par un bouton WhatsApp et prépare le message de retour.
     *
     * @param reply le bouton choisi et le jeton de l'envoi
     * @param from  le numéro WhatsApp qui a répondu
     * @return le texte à renvoyer au vendeur, ou {@code null} si la réponse ne correspond à aucun envoi pour ce numéro
     */
    public String answerFromWhatsApp(tn.ferraille.whatsapp.ButtonReply reply, String from) {
        List<Map<String, Object>> found = jdbc.queryForList("""
                select d.request_id, coalesce(nullif(u.whatsapp, ''), u.phone) as number,
                       coalesce(nullif(u.shop_name, ''), u.full_name) as seller_name
                from request_dispatches d join users u on u.id = d.seller_id where d.token = ?""", reply.token());
        if (found.isEmpty()) {
            return null;
        }
        Map<String, Object> d = found.get(0);
        String number = tn.ferraille.whatsapp.WhatsAppClient.normalize((String) d.get("number"));
        if (number == null || !number.equals(from)) {
            return null;
        }
        Long requestId = ((Number) d.get("request_id")).longValue();
        String status = jdbc.queryForObject("select status from part_requests where id = ?", String.class, requestId);
        if (!"OPEN".equals(status)) {
            return WhatsAppTexts.closed();
        }
        answer(reply.token(), new AnswerRequest(reply.available(), null, null));
        if (!reply.available()) {
            return WhatsAppTexts.thanksNo();
        }
        BuyerContact buyer = buyer(requestId);
        String buyerNumber = tn.ferraille.whatsapp.WhatsAppClient.normalize(
                buyer.whatsapp() != null && !buyer.whatsapp().isBlank() ? buyer.whatsapp() : buyer.phone());
        return WhatsAppTexts.thanksYes(buyer.name(), buyerNumber, link(reply.token()));
    }

    @Transactional(readOnly = true)
    public List<Offer> offers(Long requestId) {
        return jdbc.query("""
                select u.id, coalesce(nullif(u.shop_name, ''), u.full_name) as name, u.city, u.verified,
                       u.whatsapp, u.phone, d.price, d.note, d.answered_at
                from request_dispatches d join users u on u.id = d.seller_id
                where d.request_id = ? and d.answer = 'YES'
                order by d.answered_at""",
                (rs, i) -> new Offer(rs.getLong("id"), rs.getString("name"), rs.getString("city"),
                        rs.getBoolean("verified"), rs.getString("whatsapp"), rs.getString("phone"),
                        rs.getBigDecimal("price"), rs.getString("note"), instant(rs.getTimestamp("answered_at"))),
                requestId);
    }

    public Map<Long, Integer> offerCounts(List<Long> requestIds) {
        if (requestIds.isEmpty()) {
            return Map.of();
        }
        String in = String.join(",", requestIds.stream().map(id -> "?").toList());
        Map<Long, Integer> counts = new java.util.HashMap<>();
        jdbc.query("select request_id, count(*) as c from request_dispatches where answer = 'YES' and request_id in ("
                        + in + ") group by request_id",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> counts.put(rs.getLong("request_id"), rs.getInt("c")),
                requestIds.toArray());
        return counts;
    }

    @Transactional(readOnly = true)
    public AdminDispatch admin() {
        List<QueueItem> queue = jdbc.query("""
                select d.id, r.id as request_id, r.make, r.model, r.year, r.description, r.city, r.created_at,
                       u.id as seller_id, coalesce(nullif(u.shop_name, ''), u.full_name) as seller_name,
                       u.whatsapp, u.phone, d.token
                from request_dispatches d
                join part_requests r on r.id = d.request_id
                join users u on u.id = d.seller_id
                where d.sent_at is null and r.status = 'OPEN' and r.created_at > now() - interval '7 days'
                order by r.created_at desc, d.id
                limit 200""",
                (rs, i) -> new QueueItem(rs.getLong("id"), rs.getLong("request_id"), title(rs), rs.getString("city"),
                        instant(rs.getTimestamp("created_at")), rs.getLong("seller_id"), rs.getString("seller_name"),
                        rs.getString("whatsapp"), rs.getString("phone"), link(rs.getString("token"))));
        List<AnswerItem> answers = jdbc.query("""
                select r.id as request_id, r.make, r.model, r.year, r.description,
                       coalesce(nullif(u.shop_name, ''), u.full_name) as seller_name, u.whatsapp as seller_whatsapp,
                       d.price, d.note, d.answered_at, b.full_name as buyer_name, b.whatsapp as buyer_whatsapp,
                       b.phone as buyer_phone
                from request_dispatches d
                join part_requests r on r.id = d.request_id
                join users u on u.id = d.seller_id
                join users b on b.id = r.user_id
                where d.answer = 'YES'
                order by d.answered_at desc
                limit 100""",
                (rs, i) -> new AnswerItem(rs.getLong("request_id"), title(rs), rs.getString("seller_name"),
                        rs.getString("seller_whatsapp"), rs.getBigDecimal("price"), rs.getString("note"),
                        instant(rs.getTimestamp("answered_at")), rs.getString("buyer_name"),
                        rs.getString("buyer_whatsapp"), rs.getString("buyer_phone")));
        Map<String, Object> totals = jdbc.queryForMap("""
                select count(*) as dispatched,
                       count(*) filter (where sent_at is not null) as sent,
                       count(*) filter (where answer in ('YES', 'NO')) as answered,
                       count(*) filter (where answer = 'YES') as available
                from request_dispatches where created_at > now() - interval '30 days'""");
        return new AdminDispatch(queue, answers, totals);
    }

    /**
     * Suivi des demandes ouvertes : pour chaque demande, les vendeurs prévenus, le canal utilisé,
     * qui a ouvert la demande et qui a répondu.
     *
     * @return les demandes ouvertes des 30 derniers jours, les plus récentes d'abord
     */
    public List<TrackedRequest> tracking() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select r.id as request_id, r.make, r.model, r.year, r.description, r.created_at, b.full_name as buyer_name,
                       coalesce(nullif(u.shop_name, ''), u.full_name) as seller_name,
                       case when exists (select 1 from push_subscriptions p where p.user_id = u.id) then 'notification'
                            when u.email is not null or u.password_hash is not null or u.facebook_id is not null then 'messagerie'
                            else 'whatsapp' end as channel,
                       d.sent_at, d.seen_at, d.answer, d.price, d.answered_at, d.wa_sent_at, d.wa_error
                from part_requests r
                join users b on b.id = r.user_id
                left join request_dispatches d on d.request_id = r.id and d.answer is distinct from 'SKIP'
                left join users u on u.id = d.seller_id
                where r.status = 'OPEN' and r.created_at > now() - interval '30 days'
                order by r.created_at desc, d.answered_at desc nulls last, d.seen_at desc nulls last, d.id""");
        Map<Long, List<Map<String, Object>>> byRequest = new java.util.LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            byRequest.computeIfAbsent(((Number) row.get("request_id")).longValue(), k -> new java.util.ArrayList<>()).add(row);
        }
        List<TrackedRequest> result = new java.util.ArrayList<>();
        for (Map.Entry<Long, List<Map<String, Object>>> e : byRequest.entrySet()) {
            Map<String, Object> first = e.getValue().get(0);
            List<TrackedSeller> sellers = new java.util.ArrayList<>();
            int sent = 0;
            int seen = 0;
            int yes = 0;
            int no = 0;
            for (Map<String, Object> row : e.getValue()) {
                if (row.get("seller_name") == null) {
                    continue;
                }
                Instant sentAt = instant((Timestamp) row.get("sent_at"));
                Instant seenAt = instant((Timestamp) row.get("seen_at"));
                String answer = (String) row.get("answer");
                sent += sentAt != null ? 1 : 0;
                seen += seenAt != null || answer != null ? 1 : 0;
                yes += "YES".equals(answer) ? 1 : 0;
                no += "NO".equals(answer) ? 1 : 0;
                sellers.add(new TrackedSeller((String) row.get("seller_name"), (String) row.get("channel"), sentAt, seenAt,
                        answer, (BigDecimal) row.get("price"), instant((Timestamp) row.get("answered_at")),
                        instant((Timestamp) row.get("wa_sent_at")), (String) row.get("wa_error")));
            }
            Object year = first.get("year");
            String desc = String.valueOf(first.get("description"));
            String title = first.get("make") + " " + first.get("model") + (year != null ? " " + year : "") + " · "
                    + (desc.length() > 60 ? desc.substring(0, 60) + "…" : desc);
            result.add(new TrackedRequest(e.getKey(), title, (String) first.get("buyer_name"),
                    instant((Timestamp) first.get("created_at")), sent, seen, yes, no, sellers.size() - yes - no, sellers));
        }
        return result;
    }

    /**
     * Vendeurs qui ont des demandes en attente mais n'ont pas encore activé les notifications,
     * avec le lien personnel de leur demande la plus récente pour les inviter une fois.
     *
     * @return les vendeurs à inviter, ceux jamais invités d'abord
     */
    public List<Invite> invites() {
        return jdbc.query("""
                select u.id, coalesce(nullif(u.shop_name, ''), u.full_name) as name,
                       coalesce(nullif(u.whatsapp, ''), u.phone) as number, u.push_invited_at,
                       count(*) as open_count,
                       (array_agg(d.token order by r.created_at desc))[1] as token,
                       (array_agg(r.make || ' ' || r.model || ' : ' || r.description order by r.created_at desc))[1] as title
                from request_dispatches d
                join users u on u.id = d.seller_id
                join part_requests r on r.id = d.request_id
                where r.status = 'OPEN' and d.answer is null and r.created_at > now() - interval '30 days'
                  and coalesce(nullif(u.whatsapp, ''), u.phone) is not null
                  and not exists (select 1 from push_subscriptions p where p.user_id = u.id)
                group by u.id
                order by u.push_invited_at nulls first, count(*) desc""",
                (rs, i) -> {
                    String title = rs.getString("title");
                    return new Invite(rs.getLong("id"), rs.getString("name"), rs.getString("number"), rs.getInt("open_count"),
                            title != null && title.length() > 90 ? title.substring(0, 89) + "…" : title,
                            link(rs.getString("token")), instant(rs.getTimestamp("push_invited_at")));
                });
    }

    /**
     * Note qu'un vendeur a été invité à activer les notifications.
     *
     * @param sellerId le vendeur
     */
    public void markInvited(Long sellerId) {
        jdbc.update("update users set push_invited_at = now() where id = ?", sellerId);
    }

    public void markSent(Long dispatchId) {
        jdbc.update("update request_dispatches set sent_at = coalesce(sent_at, now()) where id = ?", dispatchId);
    }

    public void skip(Long dispatchId) {
        jdbc.update("update request_dispatches set answer = 'SKIP', sent_at = coalesce(sent_at, now()) where id = ? and answer is null",
                dispatchId);
    }

    /**
     * Renvoie toutes les demandes encore ouvertes aux vendeurs concernés qui ne les ont pas encore reçues,
     * par exemple un vendeur inscrit après la demande ou qui vient d'ajouter une marque.
     *
     * @return le nombre de nouveaux envois
     */
    @Transactional
    public int redispatchOpen() {
        List<Long> ids = jdbc.queryForList(
                "select id from part_requests where status = 'OPEN' and created_at > now() - interval '30 days'",
                Long.class);
        int total = 0;
        for (Long id : ids) {
            total += dispatch(id);
        }
        return total;
    }

    private Map<String, Object> find(String token) {
        if (token == null || token.length() < 16 || token.length() > 40) {
            throw ApiException.notFound("Lien invalide");
        }
        try {
            return jdbc.queryForMap("""
                    select d.request_id, d.seller_id, d.answer, d.price, d.note,
                           coalesce(nullif(u.shop_name, ''), u.full_name) as seller_name
                    from request_dispatches d join users u on u.id = d.seller_id
                    where d.token = ?""", token);
        } catch (EmptyResultDataAccessException e) {
            throw ApiException.notFound("Lien invalide ou expiré");
        }
    }

    private RequestSummary summary(Long requestId) {
        return jdbc.queryForObject("""
                select id, make, model, year, category, description, city, status, created_at, photo_url, vin
                from part_requests where id = ?""",
                (rs, i) -> new RequestSummary(rs.getLong("id"), rs.getString("make"), rs.getString("model"),
                        (Integer) rs.getObject("year"), rs.getString("category"), rs.getString("description"),
                        rs.getString("city"), rs.getString("status"), instant(rs.getTimestamp("created_at")),
                        rs.getString("photo_url"), rs.getString("vin")),
                requestId);
    }

    private BuyerContact buyer(Long requestId) {
        return jdbc.queryForObject("""
                select u.full_name, u.whatsapp, u.phone from part_requests r join users u on u.id = r.user_id
                where r.id = ?""",
                (rs, i) -> new BuyerContact(rs.getString("full_name"), rs.getString("whatsapp"), rs.getString("phone")),
                requestId);
    }

    private String link(String token) {
        return publicUrl + "/r/" + token;
    }

    private static String title(ResultSet rs) throws SQLException {
        Object year = rs.getObject("year");
        String desc = rs.getString("description");
        String shortDesc = desc.length() > 60 ? desc.substring(0, 60) + "…" : desc;
        return rs.getString("make") + " " + rs.getString("model") + (year != null ? " " + year : "") + " · " + shortDesc;
    }

    static String newToken() {
        byte[] bytes = new byte[18];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static Instant instant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
