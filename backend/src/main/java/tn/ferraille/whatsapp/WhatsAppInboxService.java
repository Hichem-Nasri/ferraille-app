package tn.ferraille.whatsapp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import tn.ferraille.common.ApiException;
import tn.ferraille.push.PushService;

/**
 * Boîte de réception WhatsApp : enregistre les messages reçus par le webhook de Meta
 * et permet à l'administrateur d'y répondre depuis le site.
 */
@Service
public class WhatsAppInboxService {

    public record Conversation(String waId, String name, String sellerName, String lastBody, String lastDirection,
                               Instant lastAt, long unread, boolean canReply) {
    }

    public record Message(Long id, String direction, String body, Instant createdAt, String mediaType) {
    }

    public record Setup(boolean sending, boolean signed, String webhookUrl, String verifyToken, long received) {
    }

    private static final Logger log = LoggerFactory.getLogger(WhatsAppInboxService.class);

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final WhatsAppClient client;
    private final PushService push;
    private final tn.ferraille.dispatch.DispatchService dispatch;
    private final WhatsAppAssistant assistant;
    private final tn.ferraille.dispatch.PurchaseFollowUp purchases;
    private final tn.ferraille.feedback.SaleConfirmation sales;
    private final String appSecret;
    private final String publicUrl;

    public WhatsAppInboxService(JdbcTemplate jdbc, ObjectMapper mapper, WhatsAppClient client, PushService push,
                                tn.ferraille.dispatch.DispatchService dispatch, WhatsAppAssistant assistant,
                                tn.ferraille.dispatch.PurchaseFollowUp purchases,
                                tn.ferraille.feedback.SaleConfirmation sales,
                                @Value("${ferraille.whatsapp.app-secret:}") String appSecret,
                                @Value("${ferraille.public-url:https://ferraille-tn.com}") String publicUrl) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.client = client;
        this.push = push;
        this.dispatch = dispatch;
        this.assistant = assistant;
        this.purchases = purchases;
        this.sales = sales;
        this.appSecret = appSecret == null ? "" : appSecret.trim();
        this.publicUrl = publicUrl == null || publicUrl.isBlank() ? "https://ferraille-tn.com" : publicUrl.replaceAll("/+$", "");
    }

    /**
     * Jeton de vérification du webhook, généré une seule fois et conservé en base.
     *
     * @return le jeton à saisir dans la configuration du webhook chez Meta
     */
    public String verifyToken() {
        List<String> found = jdbc.queryForList("select value from app_settings where key = 'whatsapp.verify'", String.class);
        if (!found.isEmpty()) {
            return found.get(0);
        }
        byte[] bytes = new byte[24];
        new SecureRandom().nextBytes(bytes);
        String token = HexFormat.of().formatHex(bytes);
        jdbc.update("insert into app_settings (key, value) values ('whatsapp.verify', ?) on conflict (key) do nothing", token);
        return jdbc.queryForObject("select value from app_settings where key = 'whatsapp.verify'", String.class);
    }

    /**
     * Vérifie la signature envoyée par Meta avec le secret de l'application, lorsqu'il est configuré.
     *
     * @param payload   le corps brut de la requête
     * @param signature l'en-tête {@code X-Hub-Signature-256}
     * @return {@code true} si la requête peut être traitée
     */
    public boolean signatureValid(String payload, String signature) {
        if (appSecret.isEmpty()) {
            return true;
        }
        if (signature == null || !signature.startsWith("sha256=")) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(appSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = "sha256=" + HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Enregistre les messages entrants contenus dans une notification du webhook.
     *
     * @param payload le corps JSON envoyé par Meta
     */
    public void receive(String payload) {
        try {
            JsonNode root = mapper.readTree(payload);
            for (JsonNode entry : root.path("entry")) {
                for (JsonNode change : entry.path("changes")) {
                    JsonNode value = change.path("value");
                    Map<String, String> names = new java.util.HashMap<>();
                    for (JsonNode contact : value.path("contacts")) {
                        names.put(contact.path("wa_id").asText(), contact.path("profile").path("name").asText(null));
                    }
                    for (JsonNode message : value.path("messages")) {
                        store(message, names);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("WHATSAPP webhook illisible : {}", e.getMessage());
        }
    }

    private void store(JsonNode message, Map<String, String> names) {
        String from = message.path("from").asText("").replaceAll("[^0-9]", "");
        if (from.isEmpty()) {
            return;
        }
        String type = message.path("type").asText("");
        String body = switch (type) {
            case "text" -> message.path("text").path("body").asText("");
            case "button" -> "🔘 " + message.path("button").path("text").asText("");
            case "interactive" -> "🔘 " + message.path("interactive").path("button_reply").path("title").asText(
                    message.path("interactive").path("list_reply").path("title").asText(""));
            case "image" -> "📷 Photo" + caption(message.path("image"));
            case "video" -> "🎬 Vidéo" + caption(message.path("video"));
            case "audio" -> "🎤 Message vocal";
            case "document" -> "📄 Document" + caption(message.path("document"));
            case "location" -> "📍 Position";
            case "sticker" -> "Autocollant";
            default -> "Message (" + type + ")";
        };
        String name = names.get(from);
        MediaRef media = MediaRef.of(message).orElse(null);
        int inserted = jdbc.update("""
                insert into whatsapp_messages (wa_id, contact_name, direction, body, wa_message_id, media_id, media_type)
                values (?, ?, 'IN', ?, ?, ?, ?) on conflict (wa_message_id) do nothing""",
                from, name, body.length() > 4000 ? body.substring(0, 4000) : body, message.path("id").asText(null),
                media == null ? null : media.id(), media == null ? null : media.type());
        if (inserted > 0) {
            String who = sellerName(from);
            push.notifyAdmins("📱 WhatsApp de " + (who != null ? who : name != null ? name : "+" + from),
                    body.length() > 90 ? body.substring(0, 90) + "…" : body, "/admin");
            if ("button".equals(type)) {
                String buttonPayload = message.path("button").path("payload").asText(null);
                java.util.Optional<SaleReply> sale = SaleReply.parse(buttonPayload);
                java.util.Optional<PurchaseReply> purchase = PurchaseReply.parse(buttonPayload);
                if (sale.isPresent()) {
                    answerSale(sale.get(), from);
                } else if (purchase.isPresent()) {
                    answerPurchase(purchase.get(), from);
                } else {
                    ButtonReply.parse(buttonPayload)
                            .ifPresentOrElse(reply -> answerButton(reply, from), () -> sendSellers(from));
                }
            } else if (!sendSellers(from)) {
                assist(from, name, message);
            }
        }
    }

    private void assist(String from, String name, JsonNode message) {
        try {
            String text = assistant.handle(from, name, message);
            if (text != null) {
                send(from, text);
            }
        } catch (RuntimeException e) {
            log.warn("WHATSAPP assistant : {}", e.getMessage());
        }
    }

    private boolean sendSellers(String from) {
        try {
            String text = dispatch.sellersForBuyer(from);
            if (text == null) {
                return false;
            }
            send(from, text);
            return true;
        } catch (RuntimeException e) {
            log.warn("WHATSAPP vendeurs pour l'acheteur : {}", e.getMessage());
            return false;
        }
    }

    private void send(String to, String text) {
        WhatsAppClient.Result result = client.sendText(to, text);
        if (result.sent()) {
            jdbc.update("insert into whatsapp_messages (wa_id, direction, body) values (?, 'OUT', ?)", to, text);
        }
    }

    private void answerPurchase(PurchaseReply reply, String from) {
        try {
            String text = purchases.answer(reply, from);
            if (text != null) {
                send(from, text);
            }
        } catch (RuntimeException e) {
            log.warn("WHATSAPP suivi d'achat : {}", e.getMessage());
        }
    }

    private void answerSale(SaleReply reply, String from) {
        try {
            String text = sales.answer(reply, from);
            if (text != null) {
                send(from, text);
            }
        } catch (RuntimeException e) {
            log.warn("WHATSAPP confirmation de vente : {}", e.getMessage());
        }
    }

    private void answerButton(ButtonReply reply, String from) {
        try {
            String text = dispatch.answerFromWhatsApp(reply, from);
            if (text != null) {
                send(from, text);
            }
        } catch (RuntimeException e) {
            log.warn("WHATSAPP réponse bouton : {}", e.getMessage());
        }
    }

    private String caption(JsonNode media) {
        String caption = media.path("caption").asText("");
        return caption.isBlank() ? "" : " : " + caption;
    }

    private String sellerName(String waId) {
        String local = waId.startsWith("216") && waId.length() == 11 ? waId.substring(3) : waId;
        List<String> found = jdbc.queryForList("""
                select coalesce(nullif(shop_name, ''), full_name) from users
                where regexp_replace(coalesce(whatsapp, phone, ''), '[^0-9]', '', 'g') in (?, ?)
                order by id limit 1""", String.class, waId, local);
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * Liste les conversations, les plus récentes d'abord.
     *
     * @return une ligne par contact avec son dernier message
     */
    public List<Conversation> conversations() {
        return jdbc.query("""
                select distinct on (m.wa_id) m.wa_id, m.body, m.direction, m.created_at,
                       (select max(contact_name) from whatsapp_messages x where x.wa_id = m.wa_id) as contact_name,
                       (select count(*) from whatsapp_messages x where x.wa_id = m.wa_id and x.direction = 'IN' and x.read_at is null) as unread,
                       (select max(created_at) from whatsapp_messages x where x.wa_id = m.wa_id and x.direction = 'IN') as last_in
                from whatsapp_messages m
                order by m.wa_id, m.created_at desc""",
                (rs, i) -> {
                    Timestamp lastIn = rs.getTimestamp("last_in");
                    String waId = rs.getString("wa_id");
                    return new Conversation(waId, rs.getString("contact_name"), sellerName(waId), rs.getString("body"),
                            rs.getString("direction"), rs.getTimestamp("created_at").toInstant(), rs.getLong("unread"),
                            lastIn != null && lastIn.toInstant().isAfter(Instant.now().minusSeconds(24 * 3600)));
                }).stream().sorted((a, b) -> b.lastAt().compareTo(a.lastAt())).toList();
    }

    /**
     * Messages échangés avec un contact, du plus ancien au plus récent ; les marque comme lus.
     *
     * @param waId le numéro du contact
     * @return les 200 derniers messages
     */
    public List<Message> thread(String waId) {
        String id = waId.replaceAll("[^0-9]", "");
        jdbc.update("update whatsapp_messages set read_at = now() where wa_id = ? and direction = 'IN' and read_at is null", id);
        List<Message> list = jdbc.query("""
                select id, direction, body, created_at, media_type from whatsapp_messages where wa_id = ?
                order by created_at desc limit 200""",
                (rs, i) -> new Message(rs.getLong("id"), rs.getString("direction"), rs.getString("body"),
                        rs.getTimestamp("created_at").toInstant(), rs.getString("media_type")), id);
        return list.reversed();
    }

    /**
     * Télécharge chez Meta le média joint à un message reçu. Meta le conserve 30 jours.
     *
     * @param messageId l'identifiant du message
     * @return le média, ou {@code null} s'il n'existe pas ou n'est plus disponible
     */
    public WhatsAppClient.Media media(long messageId) {
        List<String> ids = jdbc.queryForList(
                "select media_id from whatsapp_messages where id = ? and media_id is not null", String.class, messageId);
        return ids.isEmpty() ? null : client.downloadMedia(ids.get(0));
    }

    /**
     * Répond à un contact. WhatsApp n'autorise un texte libre que dans les 24 heures qui suivent son dernier message.
     *
     * @param waId le numéro du contact
     * @param text le texte de la réponse
     */
    public void reply(String waId, String text) {
        String id = waId.replaceAll("[^0-9]", "");
        String clean = text == null ? "" : text.trim();
        if (clean.isEmpty() || clean.length() > 4000) {
            throw ApiException.badRequest("Message vide ou trop long");
        }
        Timestamp lastIn = jdbc.queryForObject(
                "select max(created_at) from whatsapp_messages where wa_id = ? and direction = 'IN'", Timestamp.class, id);
        if (lastIn == null || lastIn.toInstant().isBefore(Instant.now().minusSeconds(24 * 3600))) {
            throw ApiException.badRequest("WhatsApp n'autorise une réponse libre que dans les 24 h après le dernier message du contact");
        }
        WhatsAppClient.Result result = client.sendText(id, clean);
        if (!result.sent()) {
            throw ApiException.badRequest("Envoi refusé par WhatsApp : " + result.error());
        }
        jdbc.update("insert into whatsapp_messages (wa_id, direction, body) values (?, 'OUT', ?)", id, clean);
    }

    /**
     * État de la configuration, pour guider l'administrateur.
     *
     * @return l'adresse du webhook, son jeton et ce qui est déjà actif
     */
    public Setup setup() {
        Long received = jdbc.queryForObject("select count(*) from whatsapp_messages where direction = 'IN'", Long.class);
        return new Setup(client.enabled(), !appSecret.isEmpty(), publicUrl + "/api/whatsapp/webhook", verifyToken(),
                received == null ? 0 : received);
    }
}
