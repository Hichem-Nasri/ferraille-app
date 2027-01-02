package tn.ferraille.commande;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.ferraille.chat.ChatRules;
import tn.ferraille.common.ApiException;
import tn.ferraille.dispatch.DispatchService;
import tn.ferraille.message.MessageService;
import tn.ferraille.push.PushService;
import tn.ferraille.whatsapp.WhatsAppClient;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

/**
 * Commandes de pièces passées sur le site sans paiement en ligne : l'acheteur laisse ses coordonnées et son mode de
 * remise, le vendeur accepte ou refuse depuis un lien WhatsApp, puis l'acheteur confirme la réception. La livraison
 * reste à la charge du vendeur, qui peut proposer un envoi en louage ou un retrait sur place.
 */
@Service
public class OrderRequestService {

    public static final String SELLER_TEMPLATE = "commande_vendeur";
    public static final String BUYER_TEMPLATE = "commande_reponse";
    private static final Logger log = LoggerFactory.getLogger(OrderRequestService.class);

    /**
     * Commande saisie par l'acheteur.
     *
     * @param listingId l'annonce
     * @param name      le nom
     * @param phone     le numéro de téléphone
     * @param city      la ville
     * @param mode      le mode de remise souhaité
     * @param note      une précision facultative
     * @param source    la source de la visite
     */
    public record CreateRequest(Long listingId, String name, String phone, String city, String mode, String note,
                                String source) {
    }

    /**
     * Commande vue par l'acheteur ou par le vendeur.
     *
     * @param listingId   l'annonce
     * @param piece       le titre de la pièce
     * @param price       le prix, éventuellement absent
     * @param photo       la première photo, éventuellement absente
     * @param sellerName  le nom du vendeur
     * @param sellerCity  la ville du vendeur
     * @param sellerPhone le numéro du vendeur, donné à l'acheteur une fois la commande acceptée
     * @param buyerName   le prénom de l'acheteur, ou son nom complet pour le vendeur une fois la commande acceptée
     * @param buyerPhone  le numéro de l'acheteur, donné au vendeur une fois la commande acceptée
     * @param city        la ville de l'acheteur
     * @param mode        le mode de remise demandé
     * @param finalMode   le mode de remise retenu par le vendeur
     * @param note        la précision de l'acheteur
     * @param status      {@code NEW}, {@code ACCEPTED}, {@code REFUSED}, {@code CANCELLED}, {@code DONE} ou {@code NOT_DONE}
     * @param createdAt   la date de la commande
     */
    public record View(long listingId, String piece, BigDecimal price, String photo, String sellerName, String sellerCity,
                       String sellerPhone, String buyerName, String buyerPhone, String city, String mode, String finalMode,
                       String note, String status, Instant createdAt) {
    }

    /**
     * Ligne de la liste des commandes de l'administration.
     *
     * @param id        la commande
     * @param listingId l'annonce
     * @param piece     le titre de la pièce
     * @param seller    le nom du vendeur
     * @param city      la ville de l'acheteur
     * @param mode      le mode retenu, ou demandé à défaut
     * @param status    le statut
     * @param sellerSent {@code true} si le vendeur a été prévenu sur WhatsApp
     * @param source    la source de la visite
     * @param createdAt la date de la commande
     * @param sellerPhone le numéro WhatsApp du vendeur, pour le prévenir à la main
     * @param sellerToken le jeton de la page du vendeur
     * @param buyerToken  le jeton de la page de l'acheteur
     * @param buyerName   le prénom de l'acheteur
     * @param sellerError l'erreur du dernier envoi WhatsApp au vendeur
     * @param openedAt    la date d'ouverture du lien par le vendeur
     * @param answeredAt  la date de la réponse du vendeur
     * @param buyerSent   {@code true} si l'acheteur a été prévenu de la réponse
     * @param doneAt      la date de la réception ou de l'annulation
     * @param test        {@code true} pour une commande de l'équipe
     */
    public record AdminRow(long id, long listingId, String piece, String seller, String city, String mode, String status,
                           boolean sellerSent, String source, Instant createdAt, String sellerPhone, String sellerToken,
                           String buyerToken, String buyerName, String sellerError, Instant openedAt, Instant answeredAt,
                           boolean buyerSent, Instant doneAt, boolean test) {
    }

    /**
     * Jeton de suivi donné à l'acheteur après sa commande.
     *
     * @param token le jeton de la page de suivi
     */
    public record Created(String token) {
    }

    private final JdbcTemplate jdbc;
    private final WhatsAppClient whatsApp;
    private final PushService push;

    public OrderRequestService(JdbcTemplate jdbc, WhatsAppClient whatsApp, PushService push) {
        this.jdbc = jdbc;
        this.whatsApp = whatsApp;
        this.push = push;
    }

    /**
     * Enregistre une commande et prévient le vendeur.
     *
     * @param request les informations de l'acheteur
     * @param buyerId l'acheteur connecté, ou {@code null}
     * @param test    {@code true} pour une commande de l'équipe, exclue des statistiques
     * @return le jeton de suivi
     */
    @Transactional
    public Created create(CreateRequest request, Long buyerId, boolean test) {
        if (request == null || request.listingId() == null) {
            throw ApiException.badRequest("Pièce manquante");
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select seller_id, status, title from listings where id = ?", request.listingId());
        if (rows.isEmpty()) {
            throw ApiException.notFound("Annonce introuvable");
        }
        long sellerId = ((Number) rows.get(0).get("seller_id")).longValue();
        if (!"ACTIVE".equals(rows.get(0).get("status"))) {
            throw ApiException.badRequest("Cette pièce n'est plus disponible");
        }
        if (buyerId != null && buyerId == sellerId) {
            throw ApiException.badRequest("C'est ton annonce");
        }
        String name = OrderRules.text(request.name(), 80);
        String phone = ChatRules.phone(request.phone());
        String city = OrderRules.text(request.city(), 60);
        String mode = OrderRules.mode(request.mode());
        if (name == null || name.length() < 2) {
            throw ApiException.badRequest("Indique ton nom");
        }
        if (phone == null) {
            throw ApiException.badRequest("Numéro de téléphone invalide");
        }
        if (city == null) {
            throw ApiException.badRequest("Indique ta ville");
        }
        if (mode == null) {
            throw ApiException.badRequest("Choisis comment récupérer la pièce");
        }
        List<String> existing = jdbc.queryForList("""
                select buyer_token from piece_orders where listing_id = ? and buyer_phone = ? and status in ('NEW', 'ACCEPTED')
                  and created_at > now() - interval '7 days' order by id desc limit 1""",
                String.class, request.listingId(), phone);
        if (!existing.isEmpty()) {
            return new Created(existing.get(0));
        }
        Integer today = jdbc.queryForObject(
                "select count(*) from piece_orders where buyer_phone = ? and created_at > now() - interval '1 day'",
                Integer.class, phone);
        if (today != null && today >= 5) {
            throw ApiException.badRequest("Trop de commandes aujourd'hui, réessaie demain");
        }
        String buyerToken = OrderRules.token();
        String source = MessageService.cleanSource(request.source());
        jdbc.update("""
                insert into piece_orders (listing_id, seller_id, buyer_name, buyer_phone, city, mode, note, buyer_token,
                                          seller_token, source, is_test)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                request.listingId(), sellerId, name, phone, city, mode, OrderRules.text(request.note(), 300), buyerToken,
                OrderRules.token(), source, test);
        jdbc.update("insert into contact_events (listing_id, channel, source, is_test) values (?, 'commande', ?, ?)",
                request.listingId(), source, test);
        if (!test) {
            jdbc.update("update listings set contact_clicks = contact_clicks + 1 where id = ?", request.listingId());
        }
        push.notifyAdmins(test ? "Commande de test" : "🛒 Nouvelle commande",
                "#" + request.listingId() + " " + rows.get(0).get("title") + " · " + city + " · " + mode, "/admin");
        return new Created(buyerToken);
    }

    /**
     * Donne la commande vue par l'acheteur.
     *
     * @param token le jeton de l'acheteur
     * @return la commande
     */
    public View buyerView(String token) {
        return view("buyer_token", token, false);
    }

    /**
     * Donne la commande vue par le vendeur et note qu'il a ouvert le lien.
     *
     * @param token le jeton du vendeur
     * @return la commande
     */
    @Transactional
    public View sellerView(String token) {
        jdbc.update("update piece_orders set seller_opened_at = coalesce(seller_opened_at, now()) where seller_token = ?", token);
        return view("seller_token", token, true);
    }

    /**
     * Enregistre la réponse du vendeur.
     *
     * @param token  le jeton du vendeur
     * @param action {@code ACCEPT}, {@code REFUSE} ou {@code SOLD} si la pièce est déjà vendue
     * @param mode   le mode de remise retenu pour une acceptation
     * @return la commande mise à jour
     */
    @Transactional
    public View sellerAnswer(String token, String action, String mode) {
        Map<String, Object> order = row("seller_token", token);
        long id = ((Number) order.get("id")).longValue();
        if (!"NEW".equals(order.get("status")) && !"ACCEPTED".equals(order.get("status"))) {
            return sellerView(token);
        }
        String clean = action == null ? "" : action.trim().toUpperCase(java.util.Locale.ROOT);
        switch (clean) {
            case "ACCEPT" -> {
                String finalMode = OrderRules.mode(mode);
                if (finalMode == null) {
                    finalMode = (String) order.get("mode");
                }
                jdbc.update("update piece_orders set status = 'ACCEPTED', final_mode = ?, answered_at = now(), buyer_sent_at = null where id = ?",
                        finalMode, id);
                push.notifyAdmins("✅ Commande acceptée", "#" + order.get("listing_id") + " " + order.get("title")
                        + " · " + finalMode, "/admin");
            }
            case "REFUSE", "SOLD" -> {
                jdbc.update("update piece_orders set status = 'REFUSED', answered_at = now(), buyer_sent_at = null where id = ?", id);
                if ("SOLD".equals(clean)) {
                    jdbc.update("""
                            update listings set status = 'SOLD', sold_at = coalesce(sold_at, now()), sold_via_ferraille = false,
                                updated_at = now() where id = ? and status = 'ACTIVE'""", order.get("listing_id"));
                }
                push.notifyAdmins("❌ Commande refusée", "#" + order.get("listing_id") + " " + order.get("title")
                        + ("SOLD".equals(clean) ? " · déjà vendue" : ""), "/admin");
            }
            default -> throw ApiException.badRequest("Réponse inconnue");
        }
        notifyBuyer(id);
        return sellerView(token);
    }

    /**
     * Enregistre la réponse de l'acheteur : réception de la pièce ou annulation.
     *
     * @param token  le jeton de l'acheteur
     * @param action {@code RECEIVED}, {@code NOT_RECEIVED} ou {@code CANCEL}
     * @return la commande mise à jour
     */
    @Transactional
    public View buyerAnswer(String token, String action) {
        Map<String, Object> order = row("buyer_token", token);
        long id = ((Number) order.get("id")).longValue();
        String status = (String) order.get("status");
        String clean = action == null ? "" : action.trim().toUpperCase(java.util.Locale.ROOT);
        if ("CANCEL".equals(clean) && ("NEW".equals(status) || "ACCEPTED".equals(status))) {
            jdbc.update("update piece_orders set status = 'CANCELLED', done_at = now() where id = ?", id);
            push.notifyAdmins("Commande annulée par l'acheteur", "#" + order.get("listing_id") + " " + order.get("title"), "/admin");
        } else if ("RECEIVED".equals(clean) && ("ACCEPTED".equals(status) || "NOT_DONE".equals(status))) {
            jdbc.update("update piece_orders set status = 'DONE', done_at = now() where id = ?", id);
            jdbc.update("""
                    update listings set status = 'SOLD', sold_at = coalesce(sold_at, now()), sold_via_ferraille = true,
                        updated_at = now() where id = ? and status = 'ACTIVE'""", order.get("listing_id"));
            push.notifyAdmins("💰 Vente Ferraille livrée", "#" + order.get("listing_id") + " " + order.get("title"), "/admin");
        } else if ("NOT_RECEIVED".equals(clean) && "ACCEPTED".equals(status)) {
            jdbc.update("update piece_orders set status = 'NOT_DONE', done_at = now() where id = ?", id);
            push.notifyAdmins("⚠️ Commande non reçue", "#" + order.get("listing_id") + " " + order.get("title"), "/admin");
        }
        return buyerView(token);
    }

    /**
     * Liste les dernières commandes pour l'administration, sans coordonnées des acheteurs.
     *
     * @return les 100 dernières commandes
     */
    public List<AdminRow> adminList() {
        return jdbc.query("""
                select o.id, o.listing_id, l.title, coalesce(nullif(u.shop_name, ''), u.full_name) as seller, o.city,
                       coalesce(o.final_mode, o.mode) as mode, o.status, o.seller_sent_at is not null as sent, o.source,
                       o.created_at, coalesce(nullif(u.whatsapp, ''), u.phone) as seller_phone, o.seller_token,
                       o.buyer_token, o.buyer_name, o.seller_error, o.seller_opened_at, o.answered_at,
                       o.buyer_sent_at is not null as buyer_sent, o.done_at, o.is_test
                from piece_orders o join listings l on l.id = o.listing_id join users u on u.id = o.seller_id
                order by o.id desc limit 100""",
                (rs, i) -> new AdminRow(rs.getLong("id"), rs.getLong("listing_id"), rs.getString("title"),
                        rs.getString("seller"), rs.getString("city"), rs.getString("mode"), rs.getString("status"),
                        rs.getBoolean("sent"), rs.getString("source"), rs.getTimestamp("created_at").toInstant(),
                        rs.getString("seller_phone"), rs.getString("seller_token"), rs.getString("buyer_token"),
                        OrderRules.firstName(rs.getString("buyer_name")), rs.getString("seller_error"),
                        instant(rs.getTimestamp("seller_opened_at")), instant(rs.getTimestamp("answered_at")),
                        rs.getBoolean("buyer_sent"), instant(rs.getTimestamp("done_at")), rs.getBoolean("is_test")));
    }

    /**
     * Envoie les messages en attente hors des heures calmes : nouvelles commandes aux vendeurs, réponses et relances de
     * réception aux acheteurs. Prévient l'administration des commandes sans réponse du vendeur depuis trois heures.
     */
    @Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT3M")
    public void run() {
        try {
            for (Map<String, Object> o : jdbc.queryForList("""
                    select o.id, o.listing_id, l.title from piece_orders o join listings l on l.id = o.listing_id
                    where o.status = 'NEW' and o.admin_alerted_at is null and o.created_at < now() - interval '3 hours'""")) {
                jdbc.update("update piece_orders set admin_alerted_at = now() where id = ?", o.get("id"));
                push.notifyAdmins("⏳ Commande sans réponse depuis 3 h", "#" + o.get("listing_id") + " " + o.get("title")
                        + " : appelle le vendeur", "/admin");
            }
            if (!whatsApp.enabled() || DispatchService.quietHour(ZonedDateTime.now(ZoneId.of("Africa/Tunis")).getHour())) {
                return;
            }
            for (Map<String, Object> o : jdbc.queryForList("""
                    select o.id from piece_orders o where o.status = 'NEW' and o.seller_sent_at is null
                      and o.created_at > now() - interval '3 days' order by o.id limit 20""")) {
                if (!sendSeller(((Number) o.get("id")).longValue())) {
                    break;
                }
            }
            for (Map<String, Object> o : jdbc.queryForList("""
                    select o.id from piece_orders o where o.status in ('ACCEPTED', 'REFUSED') and o.buyer_sent_at is null
                      and o.answered_at > now() - interval '3 days' order by o.id limit 20""")) {
                notifyBuyer(((Number) o.get("id")).longValue());
            }
            for (Map<String, Object> o : jdbc.queryForList("""
                    select o.id from piece_orders o where o.status = 'ACCEPTED' and o.followup_sent_at is null
                      and o.answered_at < now() - interval '2 days' order by o.id limit 20""")) {
                long id = ((Number) o.get("id")).longValue();
                jdbc.update("update piece_orders set followup_sent_at = now() where id = ?", id);
                sendBuyer(id, "وصلتك القطعة؟ أكّد من الرابط باش نعرفو اللي الأمور تعدّات مليح 🙏");
            }
        } catch (RuntimeException e) {
            log.warn("COMMANDES envoi : {}", e.getMessage());
        }
    }

    private void notifyBuyer(long id) {
        if (!whatsApp.enabled() || DispatchService.quietHour(ZonedDateTime.now(ZoneId.of("Africa/Tunis")).getHour())) {
            return;
        }
        Map<String, Object> o = jdbc.queryForMap("select status, final_mode from piece_orders where id = ?", id);
        String text = "ACCEPTED".equals(o.get("status"))
                ? "البيّاع قبلها ✅ التسليم: " + OrderRules.modeArabic((String) o.get("final_mode")) + ". كلّمو باش تتفاهمو."
                : "البيّاع ما عادش عندو القطعة ❌ انشر طلبك و نلوّجولك على بيّاع آخر.";
        if (sendBuyer(id, text)) {
            jdbc.update("update piece_orders set buyer_sent_at = now() where id = ?", id);
        }
    }

    private boolean sendBuyer(long id, String text) {
        Map<String, Object> o = jdbc.queryForMap("""
                select o.buyer_name, o.buyer_phone, o.buyer_token, l.title from piece_orders o
                join listings l on l.id = o.listing_id where o.id = ?""", id);
        String to = WhatsAppClient.normalize((String) o.get("buyer_phone"));
        if (to == null) {
            return false;
        }
        WhatsAppClient.Result result = whatsApp.sendTemplate(to, BUYER_TEMPLATE,
                List.of(DispatchService.templateText(OrderRules.firstName((String) o.get("buyer_name")), 30),
                        DispatchService.templateText((String) o.get("title"), 60), text),
                (String) o.get("buyer_token"));
        if (!result.sent()) {
            String error = result.error() == null ? "échec" : result.error();
            jdbc.update("update piece_orders set buyer_error = ? where id = ?", error.length() > 200 ? error.substring(0, 200) : error, id);
            return false;
        }
        jdbc.update("insert into whatsapp_messages (wa_id, direction, body) values (?, 'OUT', ?)", to, "[" + BUYER_TEMPLATE + "] " + text);
        return true;
    }

    private boolean sendSeller(long id) {
        Map<String, Object> o = jdbc.queryForMap("""
                select o.city, o.mode, o.seller_token, l.title, coalesce(nullif(u.whatsapp, ''), u.phone) as number
                from piece_orders o join listings l on l.id = o.listing_id join users u on u.id = o.seller_id where o.id = ?""", id);
        String to = WhatsAppClient.normalize((String) o.get("number"));
        if (to == null) {
            jdbc.update("update piece_orders set seller_sent_at = now(), seller_error = 'numéro invalide' where id = ?", id);
            return true;
        }
        if (jdbc.update("update piece_orders set seller_sent_at = now() where id = ? and seller_sent_at is null", id) == 0) {
            return true;
        }
        WhatsAppClient.Result result = whatsApp.sendTemplate(to, SELLER_TEMPLATE,
                List.of(DispatchService.templateText((String) o.get("title"), 60),
                        DispatchService.templateText((String) o.get("city"), 40),
                        OrderRules.modeArabic((String) o.get("mode"))),
                (String) o.get("seller_token"));
        if (!result.sent()) {
            String error = result.error() == null ? "échec" : result.error();
            jdbc.update("update piece_orders set seller_sent_at = null, seller_error = ? where id = ?",
                    error.length() > 200 ? error.substring(0, 200) : error, id);
            log.warn("COMMANDE {} vendeur : {}", id, error);
            return false;
        }
        jdbc.update("insert into whatsapp_messages (wa_id, direction, body) values (?, 'OUT', ?)", to,
                "[" + SELLER_TEMPLATE + "] " + o.get("title"));
        return true;
    }

    private static Instant instant(java.sql.Timestamp t) {
        return t == null ? null : t.toInstant();
    }

    private Map<String, Object> row(String column, String token) {
        List<Map<String, Object>> found = jdbc.queryForList("""
                select o.*, l.title from piece_orders o join listings l on l.id = o.listing_id
                where o.%s = ?""".formatted(column), token);
        if (found.isEmpty()) {
            throw ApiException.notFound("Commande introuvable");
        }
        return found.get(0);
    }

    private View view(String column, String token, boolean forSeller) {
        List<View> found = jdbc.query("""
                select o.listing_id, l.title, l.price, l.city as seller_city,
                       (select p.url from listing_photos p where p.listing_id = l.id order by p.position limit 1) as photo,
                       coalesce(nullif(u.shop_name, ''), u.full_name) as seller_name,
                       coalesce(nullif(u.whatsapp, ''), u.phone) as seller_phone,
                       o.buyer_name, o.buyer_phone, o.city, o.mode, o.final_mode, o.note, o.status, o.created_at
                from piece_orders o join listings l on l.id = o.listing_id join users u on u.id = o.seller_id
                where o.%s = ?""".formatted(column),
                (rs, i) -> {
                    String status = rs.getString("status");
                    boolean open = !"NEW".equals(status) && !"REFUSED".equals(status) && !"CANCELLED".equals(status);
                    return new View(rs.getLong("listing_id"), rs.getString("title"), rs.getBigDecimal("price"),
                            rs.getString("photo"), rs.getString("seller_name"), rs.getString("seller_city"),
                            !forSeller && open ? rs.getString("seller_phone") : null,
                            forSeller && open ? rs.getString("buyer_name") : OrderRules.firstName(rs.getString("buyer_name")),
                            forSeller && open ? rs.getString("buyer_phone") : null,
                            rs.getString("city"), rs.getString("mode"), rs.getString("final_mode"),
                            forSeller ? rs.getString("note") : null, status, rs.getTimestamp("created_at").toInstant());
                }, token);
        if (found.isEmpty()) {
            throw ApiException.notFound("Commande introuvable");
        }
        return found.get(0);
    }
}
