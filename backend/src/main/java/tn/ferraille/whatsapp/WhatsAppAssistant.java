package tn.ferraille.whatsapp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import tn.ferraille.common.ApiException;
import tn.ferraille.community.CommunityDtos;
import tn.ferraille.community.CommunityService;
import tn.ferraille.dispatch.DispatchService;
import tn.ferraille.listing.ListingDtos;
import tn.ferraille.listing.ListingService;
import tn.ferraille.listing.PartCondition;
import tn.ferraille.quick.QuickPublishController;
import tn.ferraille.upload.UploadController;

/**
 * Assistant WhatsApp : publie les pièces envoyées en photo par les vendeurs
 * et guide les acheteurs pour déposer une demande de pièce.
 */
@Service
public class WhatsAppAssistant {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppAssistant.class);

    private final boolean conversations;
    private static final long SESSION_SECONDS = 2 * 3600;
    private static final long ADD_PHOTOS_SECONDS = 15 * 60;
    private static final Pattern CANCEL = Pattern.compile("(?i)^\\s*(stop|annuler|الغاء|إلغاء|لا)\\s*$");
    private static final Pattern PAUSE = Pattern.compile("(?i)^\\s*(stop|arr[eê]t|pause|بركة|يزي|ما عادش|توقف|وقّف|وقف)\\s*[.!]*\\s*$");
    private static final Pattern PAUSE_PHRASE = Pattern.compile(
            "(?i)(ما ?تبعث|متبعث|لا ?تبعث|من غير ما ?تبعث|ما عادش ?تبعث|ما ?تبعثليش|ما ?تبعثولي|ma ?tab3ath|ma ?tba3ath|ne m'envoyez plus|n'envoyez plus|arr[eê]tez)");
    private static final Pattern RESUME = Pattern.compile("(?i)^\\s*(start|reprendre|ابدا|ابدأ|رجّع|رجع)\\s*[.!]*\\s*$");

    private record Contact(Long id, String city, boolean seller) {
    }

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final WhatsAppClient client;
    private final UploadController uploads;
    private final ListingService listings;
    private final CommunityService community;
    private final DispatchService dispatch;
    private final QuickPublishController publishLinks;
    private final String publicUrl;

    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.beans.factory.ObjectProvider<tn.ferraille.user.LoginLinkService> loginLinks;
    private List<CaptionParser.Vehicle> vehicles = List.of();
    private Instant vehiclesAt = Instant.EPOCH;

    public WhatsAppAssistant(JdbcTemplate jdbc, ObjectMapper mapper, WhatsAppClient client, UploadController uploads,
                             ListingService listings, CommunityService community, DispatchService dispatch,
                             QuickPublishController publishLinks,
                             @Value("${ferraille.public-url:https://ferraille-tn.com}") String publicUrl,
                             @Value("${ferraille.whatsapp.assistant:false}") boolean conversations) {
        this.jdbc = jdbc;
        this.conversations = conversations;
        this.mapper = mapper;
        this.client = client;
        this.uploads = uploads;
        this.listings = listings;
        this.community = community;
        this.dispatch = dispatch;
        this.publishLinks = publishLinks;
        this.publicUrl = publicUrl == null || publicUrl.isBlank() ? "https://ferraille-tn.com" : publicUrl.replaceAll("/+$", "");
    }

    /**
     * Traite un message reçu et prépare la réponse automatique éventuelle. Hors « stop » et « start », le robot
     * ne répond que si {@code ferraille.whatsapp.assistant} est activé : sinon l'administrateur répond lui-même.
     *
     * @param from    le numéro de l'expéditeur
     * @param name    le nom de son profil WhatsApp, éventuellement absent
     * @param message le message brut transmis par Meta
     * @return le texte à répondre, ou {@code null} si l'administrateur doit répondre lui-même
     */
    public String handle(String from, String name, JsonNode message) {
        String type = message.path("type").asText("");
        ObjectNode session = session(from);
        Contact contact = contact(from);
        if ("image".equals(type)) {
            return conversations ? image(from, contact, session, message.path("image")) : null;
        }
        if (!"text".equals(type)) {
            return null;
        }
        String text = message.path("text").path("body").asText("").trim();
        if (text.isEmpty()) {
            return null;
        }
        String kind = session == null ? null : session.path("kind").asText();
        if (session == null && contact != null && contact.seller()) {
            if (wantsPause(text)) {
                jdbc.update("update users set requests_paused = true where id = ?", contact.id());
                return AssistantTexts.requestsPaused();
            }
            if (RESUME.matcher(text).matches()) {
                jdbc.update("update users set requests_paused = false where id = ?", contact.id());
                return AssistantTexts.requestsResumed();
            }
        }
        if (!conversations) {
            return null;
        }
        if (session != null && CANCEL.matcher(text).matches() && ("BUY".equals(kind) || "SELL_PENDING".equals(kind))) {
            end(from);
            return AssistantTexts.cancelled();
        }
        if ("SELL_PENDING".equals(kind) && contact != null) {
            return publish(from, contact, photos(session), text);
        }
        if ("BUY".equals(kind)) {
            return buyStep(from, name, session, text);
        }
        if ((contact == null || !contact.seller()) && !ongoing(from)) {
            ObjectNode fresh = mapper.createObjectNode();
            fresh.put("kind", "BUY");
            fresh.put("step", "CAR");
            CaptionParser.Parsed first = CaptionParser.parse(text, vehicles());
            if (first.hasVehicle()) {
                return buyStep(from, name, fresh, text);
            }
            save(from, fresh);
            return AssistantTexts.askCar();
        }
        return null;
    }

    private String image(String from, Contact contact, ObjectNode session, JsonNode image) {
        if (contact == null || !contact.seller()) {
            if (session != null && "REGISTER".equals(session.path("kind").asText())) {
                return null;
            }
            ObjectNode hint = mapper.createObjectNode();
            hint.put("kind", "REGISTER");
            save(from, hint);
            return AssistantTexts.register(publicUrl + "/vendre");
        }
        String url = storeImage(image.path("id").asText(null));
        if (url == null) {
            return AssistantTexts.photoFailed();
        }
        String caption = image.path("caption").asText("").trim();
        String kind = session == null ? "" : session.path("kind").asText();
        if ("SELL".equals(kind) && caption.isEmpty()
                && Instant.now().getEpochSecond() - session.path("at").asLong(0) < ADD_PHOTOS_SECONDS) {
            addPhoto(contact.id(), session.path("listingId").asLong(), url);
            return null;
        }
        List<String> photos = "SELL_PENDING".equals(kind) ? photos(session) : new ArrayList<>();
        if (photos.size() < 8) {
            photos.add(url);
        }
        if (!caption.isEmpty()) {
            return publish(from, contact, photos, caption);
        }
        ObjectNode pending = mapper.createObjectNode();
        pending.put("kind", "SELL_PENDING");
        pending.set("photos", mapper.valueToTree(photos));
        save(from, pending);
        return photos.size() == 1 ? AssistantTexts.askListingDetails() : null;
    }

    private String publish(String from, Contact contact, List<String> photos, String text) {
        CaptionParser.Parsed parsed = CaptionParser.parse(text, vehicles());
        if (!parsed.hasVehicle() || parsed.part() == null || photos.isEmpty()) {
            ObjectNode pending = mapper.createObjectNode();
            pending.put("kind", "SELL_PENDING");
            pending.set("photos", mapper.valueToTree(photos));
            save(from, pending);
            return AssistantTexts.askListingDetailsAgain();
        }
        ListingDtos.ListingRequest request = new ListingDtos.ListingRequest(CaptionParser.title(parsed), text,
                parsed.category(), PartCondition.BON, parsed.price(), true,
                contact.city() == null || contact.city().isBlank() ? "Tunisie" : contact.city(), null, photos,
                List.of(new ListingDtos.FitDto(parsed.make(), parsed.model(), parsed.year(), parsed.year())), null, null);
        try {
            ListingDtos.ListingDetail created = listings.create(contact.id(), request);
            ObjectNode done = mapper.createObjectNode();
            done.put("kind", "SELL");
            done.put("listingId", created.id());
            done.put("at", Instant.now().getEpochSecond());
            save(from, done);
            return AssistantTexts.published(publicUrl + "/piece/" + created.id(), manageLink(contact.id()));
        } catch (ApiException e) {
            end(from);
            return AssistantTexts.publishFailed(e.getMessage());
        }
    }

    private String manageLink(Long userId) {
        tn.ferraille.user.LoginLinkService service = loginLinks == null ? null : loginLinks.getIfAvailable();
        if (service != null) {
            try {
                return service.link(userId, "/mes-annonces?src=whatsapp");
            } catch (RuntimeException ignored) {
                return publishLinks.link(userId).url();
            }
        }
        return publishLinks.link(userId).url();
    }

    private String buyStep(String from, String name, ObjectNode session, String text) {
        String step = session.path("step").asText("CAR");
        if ("CAR".equals(step)) {
            CaptionParser.Parsed parsed = CaptionParser.parse(text, vehicles());
            int tries = session.path("tries").asInt(0);
            if (!parsed.hasVehicle() && tries < 1) {
                session.put("tries", tries + 1);
                save(from, session);
                return AssistantTexts.askCarAgain();
            }
            session.put("make", parsed.hasVehicle() ? parsed.make() : "Autre");
            session.put("model", parsed.hasVehicle() ? parsed.model() : cut(text, 60));
            if (parsed.year() != null) {
                session.put("year", parsed.year());
            }
            if (parsed.hasVehicle() && parsed.part() != null && parsed.part().length() >= 3) {
                session.put("part", cut(parsed.part(), 500));
                session.put("step", "CITY");
                save(from, session);
                return AssistantTexts.askCity();
            }
            session.put("step", "PART");
            save(from, session);
            return AssistantTexts.askPart();
        }
        if ("PART".equals(step)) {
            if (text.length() < 3) {
                return AssistantTexts.askPart();
            }
            session.put("part", cut(text, 500));
            session.put("step", "CITY");
            save(from, session);
            return AssistantTexts.askCity();
        }
        end(from);
        String part = session.path("part").asText();
        Integer year = session.hasNonNull("year") ? session.path("year").asInt() : null;
        try {
            CommunityDtos.PartRequestView created = community.createQuickRequest(new CommunityDtos.QuickRequestCreate(
                    session.path("make").asText(), session.path("model").asText(), year,
                    CaptionParser.category(part), part, cut(text, 80),
                    name == null || name.isBlank() ? "Client WhatsApp" : cut(name.trim(), 60), "+" + from, null, null));
            int sellers = 0;
            try {
                sellers = dispatch.dispatch(created.id());
            } catch (RuntimeException e) {
                log.warn("WHATSAPP dispatch de la demande {} : {}", created.id(), e.getMessage());
            }
            return AssistantTexts.requestSent(sellers);
        } catch (ApiException e) {
            return AssistantTexts.requestFailed(e.getMessage());
        }
    }

    private boolean ongoing(String waId) {
        Integer recent = jdbc.queryForObject("""
                select count(*) from whatsapp_messages
                where wa_id = ? and created_at > now() - interval '24 hours'""", Integer.class, waId);
        return recent != null && recent > 1;
    }

    private void addPhoto(Long sellerId, long listingId, String url) {
        try {
            List<String> current = jdbc.queryForList(
                    "select url from listing_photos where listing_id = ? order by position", String.class, listingId);
            if (current.size() >= 8) {
                return;
            }
            List<String> next = new ArrayList<>(current);
            next.add(url);
            listings.updatePhotos(sellerId, false, listingId, next);
        } catch (RuntimeException e) {
            log.warn("WHATSAPP ajout de photo à l'annonce {} : {}", listingId, e.getMessage());
        }
    }

    private String storeImage(String mediaId) {
        WhatsAppClient.Media media = client.downloadMedia(mediaId);
        if (media == null) {
            return null;
        }
        try {
            return uploads.store(media.bytes(), media.contentType());
        } catch (IOException e) {
            log.warn("WHATSAPP enregistrement de la photo impossible : {}", e.getMessage());
            return null;
        }
    }

    private Contact contact(String waId) {
        String local = waId.startsWith("216") && waId.length() == 11 ? waId.substring(3) : waId;
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select u.id, u.city,
                       (u.seller_type = 'PRO' or coalesce(u.makes, '') <> ''
                        or exists (select 1 from listings l where l.seller_id = u.id)) as seller
                from users u
                where regexp_replace(coalesce(u.whatsapp, u.phone, ''), '[^0-9]', '', 'g') in (?, ?)
                  and u.full_name <> 'Compte supprimé'
                order by seller desc, u.id limit 1""", waId, local);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> r = rows.get(0);
        return new Contact(((Number) r.get("id")).longValue(), (String) r.get("city"), Boolean.TRUE.equals(r.get("seller")));
    }

    private ObjectNode session(String waId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select data, updated_at from whatsapp_sessions where wa_id = ?", waId);
        if (rows.isEmpty()) {
            return null;
        }
        Instant at = ((java.sql.Timestamp) rows.get(0).get("updated_at")).toInstant();
        if (at.isBefore(Instant.now().minusSeconds(SESSION_SECONDS))) {
            end(waId);
            return null;
        }
        try {
            JsonNode node = mapper.readTree(String.valueOf(rows.get(0).get("data")));
            return node instanceof ObjectNode o ? o : null;
        } catch (IOException e) {
            return null;
        }
    }

    private void save(String waId, ObjectNode data) {
        jdbc.update("""
                insert into whatsapp_sessions (wa_id, kind, data, updated_at) values (?, ?, ?, now())
                on conflict (wa_id) do update set kind = excluded.kind, data = excluded.data, updated_at = now()""",
                waId, data.path("kind").asText("?"), data.toString());
    }

    private void end(String waId) {
        jdbc.update("delete from whatsapp_sessions where wa_id = ?", waId);
    }

    private List<String> photos(ObjectNode session) {
        List<String> list = new ArrayList<>();
        session.path("photos").forEach(p -> list.add(p.asText()));
        return list;
    }

    private synchronized List<CaptionParser.Vehicle> vehicles() {
        if (vehiclesAt.isBefore(Instant.now().minusSeconds(600))) {
            vehicles = jdbc.query("""
                    select distinct make, model from listing_fits where coalesce(model, '') <> ''
                    union select distinct make, model from part_requests where coalesce(model, '') <> ''
                    limit 3000""",
                    (rs, i) -> new CaptionParser.Vehicle(rs.getString("make"), rs.getString("model")));
            vehiclesAt = Instant.now();
        }
        return vehicles;
    }

    private static String cut(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }

    /**
     * Indique si un vendeur demande à ne plus recevoir de demandes : un mot seul comme « stop », ou une phrase
     * comme « من غير ما تبعث ».
     *
     * @param text le message du vendeur
     * @return vrai si le vendeur veut mettre les demandes en pause
     */
    static boolean wantsPause(String text) {
        return text != null && (PAUSE.matcher(text).matches() || PAUSE_PHRASE.matcher(text).find());
    }
}
