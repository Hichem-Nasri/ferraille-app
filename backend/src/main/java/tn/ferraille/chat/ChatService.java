package tn.ferraille.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.ferraille.common.ApiException;
import tn.ferraille.community.CommunityDtos;
import tn.ferraille.community.CommunityDtos.PartRequestView;
import tn.ferraille.community.CommunityService;
import tn.ferraille.dispatch.DispatchService;
import tn.ferraille.listing.Category;
import tn.ferraille.message.MessageService;
import tn.ferraille.push.PushService;
import tn.ferraille.security.AuthenticatedUser;
import tn.ferraille.seo.Slugs;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Discussions écrites entre un acheteur et le vendeur d'une annonce, sans quitter le site.
 */
@Service
public class ChatService {

    public static final String BUYER = "BUYER";
    public static final String SELLER = "SELLER";
    public static final String TEAM = "TEAM";
    public static final String ADMIN = "ADMIN";

    public record StartRequest(@NotBlank @Size(max = 80) String name,
                               @NotBlank @Size(max = 30) String phone,
                               @NotBlank @Size(max = 1000) String body,
                               @Size(max = 60) String source) {
    }

    public record PostRequest(@NotBlank @Size(max = 1000) String body) {
    }

    public record Started(Long id, String token) {
    }

    public record ChatMessage(Long id, String author, String body, Instant createdAt) {
    }

    public record ConversationView(Long id, String role, String status, String soldBy, Long listingId,
                                   String listingTitle, String listingSlug, BigDecimal price, String photo,
                                   String sellerName, String buyerName, String buyerPhone, List<ChatMessage> messages,
                                   Escalation escalated) {
    }

    public record Escalation(Long id, String make, String model, Integer year, String description) {
    }

    public record ConversationSummary(Long id, Long listingId, String listingTitle, String buyerName, String lastBody,
                                      String lastAuthor, Instant lastMessageAt, boolean unread, String status) {
    }

    public record AdminConversation(Long id, Long listingId, String listingTitle, Long sellerId, String sellerName,
                                    String sellerPhone, String buyerName, String buyerPhone, String sellerToken,
                                    String buyerToken, String status, String soldBy, long messages, long sellerMessages,
                                    String lastBody, String lastAuthor, Instant lastMessageAt, boolean sellerRead,
                                    Instant sellerLinkSentAt, Instant createdAt, boolean test) {
    }

    private record Access(Map<String, Object> row, String role) {
    }

    /**
     * Délai sans réponse du vendeur après lequel l'acheteur peut transmettre sa recherche aux autres vendeurs.
     */
    public static final int ESCALATION_MINUTES = 60;

    private final JdbcTemplate jdbc;
    private final PushService push;
    private final tn.ferraille.whatsapp.SellerNotifier sellerNotifier;
    private final CommunityService community;
    private final DispatchService dispatch;

    public ChatService(JdbcTemplate jdbc, PushService push, CommunityService community, DispatchService dispatch,
                       tn.ferraille.whatsapp.SellerNotifier sellerNotifier) {
        this.sellerNotifier = sellerNotifier;
        this.jdbc = jdbc;
        this.push = push;
        this.community = community;
        this.dispatch = dispatch;
    }

    /**
     * Ouvre une discussion sur une annonce avec un premier message de l'acheteur.
     *
     * @param listingId annonce concernée
     * @param user      acheteur connecté, ou {@code null}
     * @param request   nom, numéro et premier message
     * @param test      vrai pour un clic de l'équipe, exclu des statistiques
     * @return identifiant et jeton d'accès de l'acheteur
     */
    @Transactional
    public Started start(Long listingId, AuthenticatedUser user, StartRequest request, boolean test) {
        List<Map<String, Object>> rows = jdbc.queryForList("select seller_id, status, title from listings where id = ?", listingId);
        if (rows.isEmpty()) {
            throw ApiException.notFound("Annonce introuvable");
        }
        Long sellerId = ((Number) rows.get(0).get("seller_id")).longValue();
        if (!"ACTIVE".equals(rows.get(0).get("status"))) {
            throw ApiException.badRequest("Cette annonce n'est plus disponible");
        }
        if (user != null && sellerId.equals(user.id())) {
            throw ApiException.badRequest("C'est ton annonce");
        }
        String phone = ChatRules.phone(request.phone());
        if (phone == null) {
            throw ApiException.badRequest("Numéro de téléphone invalide");
        }
        String body = ChatRules.body(request.body());
        if (body == null) {
            throw ApiException.badRequest("Écris un message");
        }
        Integer recent = jdbc.queryForObject(
                "select count(*) from conversations where buyer_phone = ? and created_at > now() - interval '1 hour'",
                Integer.class, phone);
        if (recent != null && recent >= 8) {
            throw ApiException.badRequest("Trop de discussions ouvertes, réessaie dans une heure");
        }
        String name = request.name().trim();
        String buyerToken = ChatRules.token();
        String sellerToken = ChatRules.token();
        String source = MessageService.cleanSource(request.source());
        Long id = jdbc.queryForObject("""
                insert into conversations (listing_id, seller_id, buyer_id, buyer_name, buyer_phone, buyer_token,
                                           seller_token, source, is_test, last_author, buyer_read_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, 'BUYER', now()) returning id""",
                Long.class, listingId, sellerId, user == null ? null : user.id(), name, phone, buyerToken, sellerToken,
                source, test);
        jdbc.update("insert into chat_messages (conversation_id, author, body) values (?, 'BUYER', ?)", id, body);
        jdbc.update("insert into contact_events (listing_id, channel, source, is_test) values (?, 'discussion', ?, ?)",
                listingId, source, test);
        if (!test) {
            jdbc.update("update listings set contact_clicks = contact_clicks + 1 where id = ?", listingId);
        }
        String title = String.valueOf(rows.get(0).get("title"));
        if (!test) {
            push.notifyUser(sellerId, "💬 Un client t'écrit", name + " : « " + preview(body) + " » (" + title + ")",
                    "/discussion/" + id + "?k=" + sellerToken);
            sellerNotifier.notify(sellerId, tn.ferraille.whatsapp.SellerNotifier.FROM_BUYER, title, body,
                    "/discussion/" + id + "?k=" + sellerToken);
            push.notifyAdmins("💬 Nouvelle discussion", name + " → « " + title + " » : " + preview(body),
                    "/admin?tab=discussions");
        }
        return new Started(id, buyerToken);
    }

    /**
     * Retourne une discussion et marque comme lus les messages de l'autre partie.
     *
     * @param id    discussion
     * @param token jeton de l'acheteur ou du vendeur, facultatif si l'utilisateur est connecté
     * @param user  utilisateur connecté, ou {@code null}
     * @return la discussion vue par son lecteur
     */
    @Transactional
    public ConversationView view(Long id, String token, AuthenticatedUser user) {
        Access access = access(id, token, user);
        if (BUYER.equals(access.role())) {
            jdbc.update("update conversations set buyer_read_at = now() where id = ?", id);
        } else if (SELLER.equals(access.role())) {
            jdbc.update("update conversations set seller_read_at = now() where id = ?", id);
        }
        Map<String, Object> row = jdbc.queryForMap("""
                select c.id, c.status, c.sold_by, c.listing_id, l.title, l.price, c.buyer_name, c.buyer_phone,
                       c.escalated_request_id,
                       coalesce(nullif(u.shop_name, ''), u.full_name) as seller_name,
                       (select p.url from listing_photos p where p.listing_id = l.id order by p.position limit 1) as photo
                from conversations c join listings l on l.id = c.listing_id join users u on u.id = c.seller_id
                where c.id = ?""", id);
        List<ChatMessage> messages = jdbc.query(
                "select id, author, body, created_at from chat_messages where conversation_id = ? order by id limit 300",
                (rs, i) -> new ChatMessage(rs.getLong("id"), rs.getString("author"), rs.getString("body"),
                        instant(rs.getTimestamp("created_at"))), id);
        boolean showPhone = !BUYER.equals(access.role());
        String title = String.valueOf(row.get("title"));
        Escalation escalated = null;
        if (row.get("escalated_request_id") != null) {
            escalated = jdbc.query("select id, make, model, year, description from part_requests where id = ?",
                    (rs, i) -> new Escalation(rs.getLong("id"), rs.getString("make"), rs.getString("model"),
                            (Integer) rs.getObject("year"), rs.getString("description")),
                    ((Number) row.get("escalated_request_id")).longValue()).stream().findFirst().orElse(null);
        }
        return new ConversationView(id, access.role(), (String) row.get("status"), (String) row.get("sold_by"),
                ((Number) row.get("listing_id")).longValue(), title, Slugs.of(title), (BigDecimal) row.get("price"),
                (String) row.get("photo"), (String) row.get("seller_name"), (String) row.get("buyer_name"),
                showPhone ? (String) row.get("buyer_phone") : null, messages, escalated);
    }

    /**
     * Ajoute un message à une discussion.
     *
     * @param id      discussion
     * @param token   jeton d'accès, facultatif si l'utilisateur est connecté
     * @param user    utilisateur connecté, ou {@code null}
     * @param request texte du message
     */
    @Transactional
    public void post(Long id, String token, AuthenticatedUser user, PostRequest request) {
        Access access = access(id, token, user);
        String body = ChatRules.body(request.body());
        if (body == null) {
            throw ApiException.badRequest("Écris un message");
        }
        Integer count = jdbc.queryForObject("select count(*) from chat_messages where conversation_id = ?", Integer.class, id);
        if (count != null && count >= 300) {
            throw ApiException.badRequest("Cette discussion est complète, continue par téléphone");
        }
        String author = ADMIN.equals(access.role()) ? TEAM : access.role();
        jdbc.update("insert into chat_messages (conversation_id, author, body) values (?, ?, ?)", id, author, body);
        String readColumn = BUYER.equals(author) ? ", buyer_read_at = now()" : SELLER.equals(author) ? ", seller_read_at = now()" : "";
        jdbc.update("update conversations set last_message_at = now(), last_author = ?" + readColumn + " where id = ?", author, id);
        Map<String, Object> row = access.row();
        if (Boolean.TRUE.equals(row.get("is_test"))) {
            return;
        }
        String title = String.valueOf(row.get("title"));
        if (BUYER.equals(author)) {
            push.notifyUser(((Number) row.get("seller_id")).longValue(), "💬 " + row.get("buyer_name"),
                    preview(body) + " (" + title + ")", "/discussion/" + id + "?k=" + row.get("seller_token"));
            sellerNotifier.notify(((Number) row.get("seller_id")).longValue(), tn.ferraille.whatsapp.SellerNotifier.FROM_BUYER,
                    title, body, "/discussion/" + id + "?k=" + row.get("seller_token"));
        } else {
            String buyerUrl = "/discussion/" + id + "?k=" + row.get("buyer_token");
            if (row.get("buyer_id") != null) {
                push.notifyUser(((Number) row.get("buyer_id")).longValue(), "💬 Réponse du vendeur",
                        preview(body) + " (" + title + ")", buyerUrl);
            }
            if (!SELLER.equals(author)) {
                return;
            }
            sellerNotifier.notifyPhone((String) row.get("buyer_phone"), tn.ferraille.whatsapp.SellerNotifier.FROM_SELLER,
                    title, body, buyerUrl);
        }
    }

    /**
     * Enregistre la vente : le vendeur indique avoir vendu, ou l'acheteur confirme son achat.
     *
     * @param id    discussion
     * @param token jeton d'accès, facultatif si l'utilisateur est connecté
     * @param user  utilisateur connecté, ou {@code null}
     */
    @Transactional
    public void sold(Long id, String token, AuthenticatedUser user) {
        Access access = access(id, token, user);
        String role = access.role();
        if (!BUYER.equals(role) && !SELLER.equals(role)) {
            throw ApiException.forbidden("Seuls l'acheteur et le vendeur peuvent confirmer la vente");
        }
        String previous = (String) access.row().get("sold_by");
        if (role.equals(previous) || "BOTH".equals(previous)) {
            return;
        }
        String soldBy = previous == null ? role : "BOTH";
        jdbc.update("update conversations set status = 'SOLD', sold_by = ?, sold_at = coalesce(sold_at, now()) where id = ?",
                soldBy, id);
        String text = SELLER.equals(role)
                ? "✅ Le vendeur a indiqué que la pièce est vendue à cet acheteur."
                : "🤝 L'acheteur a confirmé avoir acheté la pièce.";
        jdbc.update("insert into chat_messages (conversation_id, author, body) values (?, 'SYSTEM', ?)", id, text);
        jdbc.update("update conversations set last_message_at = now() where id = ?", id);
        if (!Boolean.TRUE.equals(access.row().get("is_test"))) {
            push.notifyAdmins("🎉 Vente " + ("BOTH".equals(soldBy) ? "confirmée par les deux" : SELLER.equals(role) ? "annoncée par le vendeur" : "confirmée par l'acheteur"),
                    "« " + access.row().get("title") + " »", "/admin?tab=discussions");
        }
    }

    /**
     * Transmet la recherche de l'acheteur aux autres vendeurs quand le vendeur de l'annonce ne répond pas.
     * Crée une demande de pièce au nom de l'acheteur à partir de l'annonce, puis l'envoie aux vendeurs concernés.
     *
     * @param id    discussion
     * @param token jeton de l'acheteur, facultatif s'il est connecté
     * @param user  utilisateur connecté, ou {@code null}
     * @return la demande créée
     */
    public Escalation escalate(Long id, String token, AuthenticatedUser user) {
        Access access = access(id, token, user);
        if (!BUYER.equals(access.role())) {
            throw ApiException.forbidden("Seul l'acheteur peut relancer sa recherche");
        }
        Map<String, Object> row = access.row();
        if (row.get("escalated_request_id") != null) {
            throw ApiException.conflict("Ta recherche a déjà été transmise aux autres vendeurs");
        }
        if (!"OPEN".equals(row.get("status"))) {
            throw ApiException.badRequest("Cette discussion est terminée");
        }
        Integer sellerMessages = jdbc.queryForObject(
                "select count(*) from chat_messages where conversation_id = ? and author = 'SELLER'", Integer.class, id);
        if (sellerMessages != null && sellerMessages > 0) {
            throw ApiException.badRequest("Le vendeur t'a déjà répondu");
        }
        Boolean late = jdbc.queryForObject(
                "select created_at < now() - make_interval(mins => ?) from conversations where id = ?",
                Boolean.class, ESCALATION_MINUTES, id);
        if (!Boolean.TRUE.equals(late)) {
            throw ApiException.badRequest("Laisse un peu de temps au vendeur pour répondre");
        }
        Long listingId = ((Number) row.get("listing_id")).longValue();
        List<Map<String, Object>> fits = jdbc.queryForList(
                "select make, model, year_from from listing_fits where listing_id = ? limit 1", listingId);
        Map<String, Object> listing = jdbc.queryForMap("select title, category, city from listings where id = ?", listingId);
        String make = fits.isEmpty() ? "Autre" : String.valueOf(fits.get(0).get("make"));
        String model = fits.isEmpty() || fits.get(0).get("model") == null || String.valueOf(fits.get(0).get("model")).isBlank()
                ? "Tous modèles" : String.valueOf(fits.get(0).get("model"));
        Integer year = fits.isEmpty() || fits.get(0).get("year_from") == null ? null : ((Number) fits.get(0).get("year_from")).intValue();
        String description = "Je cherche : " + listing.get("title");
        description = description.length() > 500 ? description.substring(0, 500) : description;
        Category category = null;
        if (listing.get("category") != null) {
            try {
                category = Category.valueOf(String.valueOf(listing.get("category")));
            } catch (IllegalArgumentException e) {
                category = null;
            }
        }
        PartRequestView request = community.createQuickRequest(new CommunityDtos.QuickRequestCreate(
                make.length() > 60 ? make.substring(0, 60) : make, model.length() > 60 ? model.substring(0, 60) : model,
                year, category, description, null, String.valueOf(row.get("buyer_name")),
                "+" + row.get("buyer_phone"), null, null));
        jdbc.update("update conversations set escalated_request_id = ?, escalated_at = now() where id = ?", request.id(), id);
        jdbc.update("insert into chat_messages (conversation_id, author, body) values (?, 'SYSTEM', ?)", id,
                "📣 Le vendeur n'a pas répondu : ta recherche a été transmise aux autres vendeurs.");
        if (Boolean.TRUE.equals(row.get("is_test"))) {
            jdbc.update("update part_requests set status = 'CLOSED' where id = ?", request.id());
        } else {
            try {
                dispatch.dispatch(request.id());
            } catch (RuntimeException e) {
                org.slf4j.LoggerFactory.getLogger(ChatService.class).warn("Relance de la discussion {} : {}", id, e.getMessage());
            }
            push.notifyAdmins("📣 Vendeur sans réponse", "« " + row.get("title") + " » : recherche transmise aux autres vendeurs",
                    "/admin?tab=discussions");
        }
        return new Escalation(request.id(), request.make(), request.model(), request.year(), request.description());
    }

    /**
     * Liste les discussions d'un vendeur connecté.
     *
     * @param sellerId vendeur
     * @return discussions, les plus récentes d'abord
     */
    public List<ConversationSummary> forSeller(Long sellerId) {
        return jdbc.query("""
                select c.id, c.listing_id, l.title, c.buyer_name, c.last_author, c.last_message_at, c.status,
                       (c.last_author = 'BUYER' and (c.seller_read_at is null or c.seller_read_at < c.last_message_at)) as unread,
                       (select m.body from chat_messages m where m.conversation_id = c.id order by m.id desc limit 1) as last_body
                from conversations c join listings l on l.id = c.listing_id
                where c.seller_id = ? order by c.last_message_at desc limit 100""",
                (rs, i) -> new ConversationSummary(rs.getLong("id"), rs.getLong("listing_id"), rs.getString("title"),
                        rs.getString("buyer_name"), rs.getString("last_body"), rs.getString("last_author"),
                        instant(rs.getTimestamp("last_message_at")), rs.getBoolean("unread"), rs.getString("status")),
                sellerId);
    }

    /**
     * Compte les discussions où le vendeur a un message non lu.
     *
     * @param sellerId vendeur
     * @return nombre de discussions non lues
     */
    public long unreadForSeller(Long sellerId) {
        Long count = jdbc.queryForObject("""
                select count(*) from conversations
                where seller_id = ? and last_author = 'BUYER' and (seller_read_at is null or seller_read_at < last_message_at)""",
                Long.class, sellerId);
        return count == null ? 0 : count;
    }

    /**
     * Liste toutes les discussions pour l'administration.
     *
     * @return discussions récentes avec les coordonnées utiles pour relancer
     */
    public List<AdminConversation> forAdmin() {
        return jdbc.query("""
                select c.id, c.listing_id, l.title, c.seller_id, coalesce(nullif(u.shop_name, ''), u.full_name) as seller_name,
                       coalesce(nullif(u.whatsapp, ''), u.phone) as seller_phone, c.buyer_name, c.buyer_phone,
                       c.seller_token, c.buyer_token, c.status, c.sold_by, c.last_author, c.last_message_at,
                       c.seller_link_sent_at, c.created_at, c.is_test,
                       (c.seller_read_at is not null and c.seller_read_at >= c.last_message_at) as seller_read,
                       (select count(*) from chat_messages m where m.conversation_id = c.id) as messages,
                       (select count(*) from chat_messages m where m.conversation_id = c.id and m.author = 'SELLER') as seller_messages,
                       (select m.body from chat_messages m where m.conversation_id = c.id order by m.id desc limit 1) as last_body
                from conversations c join listings l on l.id = c.listing_id join users u on u.id = c.seller_id
                order by c.last_message_at desc limit 150""",
                (rs, i) -> new AdminConversation(rs.getLong("id"), rs.getLong("listing_id"), rs.getString("title"),
                        rs.getLong("seller_id"), rs.getString("seller_name"), rs.getString("seller_phone"),
                        rs.getString("buyer_name"), rs.getString("buyer_phone"), rs.getString("seller_token"),
                        rs.getString("buyer_token"), rs.getString("status"), rs.getString("sold_by"),
                        rs.getLong("messages"), rs.getLong("seller_messages"), rs.getString("last_body"),
                        rs.getString("last_author"), instant(rs.getTimestamp("last_message_at")),
                        rs.getBoolean("seller_read"), instant(rs.getTimestamp("seller_link_sent_at")),
                        instant(rs.getTimestamp("created_at")), rs.getBoolean("is_test")));
    }

    /**
     * Note que l'administrateur a transmis le lien de la discussion au vendeur.
     *
     * @param id discussion
     */
    public void linkSent(Long id) {
        jdbc.update("update conversations set seller_link_sent_at = now() where id = ?", id);
    }

    private Access access(Long id, String token, AuthenticatedUser user) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select c.*, l.title from conversations c join listings l on l.id = c.listing_id where c.id = ?""", id);
        if (rows.isEmpty()) {
            throw ApiException.notFound("Discussion introuvable");
        }
        Map<String, Object> row = rows.get(0);
        if (token != null && !token.isBlank()) {
            if (token.equals(row.get("seller_token"))) {
                return new Access(row, SELLER);
            }
            if (token.equals(row.get("buyer_token"))) {
                return new Access(row, BUYER);
            }
        }
        if (user != null) {
            if (user.id().equals(number(row.get("seller_id")))) {
                return new Access(row, SELLER);
            }
            if (user.id().equals(number(row.get("buyer_id")))) {
                return new Access(row, BUYER);
            }
            if ("ADMIN".equals(user.role())) {
                return new Access(row, ADMIN);
            }
        }
        throw ApiException.notFound("Discussion introuvable");
    }

    private static Long number(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    private static String preview(String body) {
        String flat = body.replaceAll("\\s+", " ");
        return flat.length() > 90 ? flat.substring(0, 89) + "…" : flat;
    }

    private static Instant instant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
