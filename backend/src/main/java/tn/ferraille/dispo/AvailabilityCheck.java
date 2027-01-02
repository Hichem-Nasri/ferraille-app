package tn.ferraille.dispo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.ferraille.dispatch.DispatchService;
import tn.ferraille.push.PushService;
import tn.ferraille.whatsapp.WhatsAppClient;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Point hebdomadaire avec les vendeurs : chaque lundi, un vendeur dont des pièces ont été contactées dans la semaine
 * reçoit sur WhatsApp le modèle {@link #TEMPLATE} avec un lien vers la liste de ces pièces, où il indique celles qui
 * sont vendues et si la vente s'est faite grâce à Ferraille.
 */
@Service
public class AvailabilityCheck {

    public static final String TEMPLATE = "point_dispo";
    private static final int MAX_PER_PASS = 30;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Logger log = LoggerFactory.getLogger(AvailabilityCheck.class);

    /**
     * Pièce à mettre à jour par le vendeur.
     *
     * @param id       l'annonce
     * @param title    le titre
     * @param price    le prix, éventuellement absent
     * @param photo    la première photo, éventuellement absente
     * @param contacts le nombre de contacts reçus dans la semaine
     * @param answer   la réponse déjà donnée, {@code SOLD} ou {@code AVAILABLE}, ou {@code null}
     * @param via      {@code true} si la vente s'est faite grâce à Ferraille, ou {@code null}
     */
    public record Piece(long id, String title, BigDecimal price, String photo, long contacts, String answer, Boolean via) {
    }

    /**
     * Contenu de la page ouverte depuis le lien WhatsApp.
     *
     * @param sellerName le nom affiché du vendeur
     * @param pieces     les pièces contactées
     */
    public record View(String sellerName, List<Piece> pieces) {
    }

    private final JdbcTemplate jdbc;
    private final WhatsAppClient whatsApp;
    private final PushService push;

    public AvailabilityCheck(JdbcTemplate jdbc, WhatsAppClient whatsApp, PushService push) {
        this.jdbc = jdbc;
        this.whatsApp = whatsApp;
        this.push = push;
    }

    /**
     * Prépare chaque lundi matin un point pour les vendeurs dont des pièces en ligne ont été contactées dans les sept
     * derniers jours.
     */
    @Scheduled(cron = "0 0 10 * * MON", zone = "Africa/Tunis")
    public void prepare() {
        try {
            List<Map<String, Object>> sellers = jdbc.queryForList("""
                    select l.seller_id, count(distinct l.id) as pieces
                    from contact_events e join listings l on l.id = e.listing_id join users u on u.id = l.seller_id
                    where not e.is_test and e.created_at > now() - interval '7 days' and l.status = 'ACTIVE'
                      and u.role <> 'ADMIN' and coalesce(nullif(u.whatsapp, ''), u.phone, '') <> ''
                      and not exists (select 1 from availability_checks a where a.seller_id = l.seller_id
                                      and a.created_at > now() - interval '6 days')
                    group by l.seller_id""");
            for (Map<String, Object> s : sellers) {
                jdbc.update("insert into availability_checks (seller_id, token, pieces) values (?, ?, ?)",
                        ((Number) s.get("seller_id")).longValue(), token(), ((Number) s.get("pieces")).intValue());
            }
            if (!sellers.isEmpty()) {
                push.notifyAdmins("Point dispo vendeurs", sellers.size() + " vendeur(s) à interroger cette semaine", "/admin");
            }
            send();
        } catch (RuntimeException e) {
            log.warn("POINT DISPO préparation : {}", e.getMessage());
        }
    }

    /**
     * Envoie les points pas encore partis, hors des heures calmes. S'arrête au premier échec, par exemple tant que Meta
     * n'a pas validé le modèle, pour réessayer au passage suivant.
     */
    @Scheduled(fixedDelayString = "PT30M", initialDelayString = "PT6M")
    public void send() {
        if (!whatsApp.enabled() || DispatchService.quietHour(ZonedDateTime.now(ZoneId.of("Africa/Tunis")).getHour())) {
            return;
        }
        try {
            for (Map<String, Object> row : jdbc.queryForList("""
                    select a.id, a.token, a.pieces, coalesce(nullif(u.shop_name, ''), u.full_name) as name,
                           coalesce(nullif(u.whatsapp, ''), u.phone) as number
                    from availability_checks a join users u on u.id = a.seller_id
                    where a.sent_at is null and a.created_at > now() - interval '2 days'
                    order by a.id limit ?""", MAX_PER_PASS)) {
                if (!sendOne(row)) {
                    break;
                }
            }
        } catch (RuntimeException e) {
            log.warn("POINT DISPO envoi : {}", e.getMessage());
        }
    }

    /**
     * Donne les pièces à mettre à jour pour un lien.
     *
     * @param token le jeton du lien
     * @return le nom du vendeur et ses pièces
     */
    @Transactional
    public View view(String token) {
        Map<String, Object> check = check(token);
        long id = ((Number) check.get("id")).longValue();
        jdbc.update("update availability_checks set opened_at = coalesce(opened_at, now()) where id = ?", id);
        List<Piece> pieces = jdbc.query("""
                select l.id, l.title, l.price,
                       (select p.url from listing_photos p where p.listing_id = l.id order by p.position limit 1) as photo,
                       (select count(*) from contact_events e where e.listing_id = l.id and not e.is_test
                          and e.created_at between a.created_at - interval '7 days' and a.created_at) as contacts,
                       r.answer, r.via_ferraille
                from availability_checks a
                join listings l on l.seller_id = a.seller_id
                left join availability_answers r on r.check_id = a.id and r.listing_id = l.id
                where a.id = ? and (r.answer is not null or (l.status = 'ACTIVE' and exists (
                    select 1 from contact_events e where e.listing_id = l.id and not e.is_test
                      and e.created_at between a.created_at - interval '7 days' and a.created_at)))
                order by contacts desc, l.id desc""",
                (rs, i) -> new Piece(rs.getLong("id"), rs.getString("title"), rs.getBigDecimal("price"),
                        rs.getString("photo"), rs.getLong("contacts"), rs.getString("answer"),
                        (Boolean) rs.getObject("via_ferraille")),
                id);
        return new View((String) check.get("name"), pieces);
    }

    /**
     * Enregistre la réponse du vendeur pour une pièce ; une pièce vendue est retirée du site.
     *
     * @param token     le jeton du lien
     * @param listingId l'annonce
     * @param sold      {@code true} si la pièce est vendue
     * @param via       {@code true} si la vente s'est faite grâce à Ferraille, {@code null} si la pièce est disponible
     * @return la page mise à jour
     */
    @Transactional
    public View answer(String token, long listingId, boolean sold, Boolean via) {
        Map<String, Object> check = check(token);
        long id = ((Number) check.get("id")).longValue();
        long sellerId = ((Number) check.get("seller_id")).longValue();
        List<String> titles = jdbc.queryForList("select title from listings where id = ? and seller_id = ?",
                String.class, listingId, sellerId);
        if (titles.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        jdbc.update("""
                insert into availability_answers (check_id, listing_id, answer, via_ferraille) values (?, ?, ?, ?)
                on conflict (check_id, listing_id) do update set answer = excluded.answer,
                    via_ferraille = excluded.via_ferraille, answered_at = now()""",
                id, listingId, sold ? "SOLD" : "AVAILABLE", sold ? via : null);
        if (sold) {
            jdbc.update("""
                    update listings set status = 'SOLD', sold_at = coalesce(sold_at, now()), sold_via_ferraille = ?,
                        updated_at = now() where id = ? and status in ('ACTIVE', 'SOLD')""", Boolean.TRUE.equals(via), listingId);
            push.notifyAdmins(Boolean.TRUE.equals(via) ? "💰 Vente Ferraille déclarée par le vendeur" : "Pièce vendue hors Ferraille",
                    "#" + listingId + " " + titles.get(0), "/admin");
        } else {
            jdbc.update("update listings set status = 'ACTIVE', sold_at = null, sold_via_ferraille = null, updated_at = now() "
                    + "where id = ? and status = 'SOLD' and exists (select 1 from availability_answers r where r.check_id = ? "
                    + "and r.listing_id = ?)", listingId, id, listingId);
        }
        return view(token);
    }

    private Map<String, Object> check(String token) {
        List<Map<String, Object>> found = jdbc.queryForList("""
                select a.id, a.seller_id, coalesce(nullif(u.shop_name, ''), u.full_name) as name
                from availability_checks a join users u on u.id = a.seller_id
                where a.token = ? and a.created_at > now() - interval '30 days'""", token);
        if (found.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return found.get(0);
    }

    private boolean sendOne(Map<String, Object> row) {
        long id = ((Number) row.get("id")).longValue();
        String to = WhatsAppClient.normalize((String) row.get("number"));
        if (to == null) {
            jdbc.update("update availability_checks set sent_at = now(), wa_error = 'numéro invalide' where id = ?", id);
            return true;
        }
        if (jdbc.update("update availability_checks set sent_at = now() where id = ? and sent_at is null", id) == 0) {
            return true;
        }
        String name = DispatchService.templateText(firstName((String) row.get("name")), 40);
        String pieces = String.valueOf(((Number) row.get("pieces")).intValue());
        WhatsAppClient.Result result = whatsApp.sendTemplate(to, TEMPLATE, List.of(name, pieces), (String) row.get("token"));
        if (!result.sent()) {
            String error = result.error() == null ? "échec" : result.error();
            jdbc.update("update availability_checks set sent_at = null, wa_error = ? where id = ?",
                    error.length() > 200 ? error.substring(0, 200) : error, id);
            log.warn("POINT DISPO {} : {}", id, error);
            return false;
        }
        jdbc.update("insert into whatsapp_messages (wa_id, direction, body) values (?, 'OUT', ?)", to,
                "[" + TEMPLATE + "] " + pieces + " pièce(s)");
        return true;
    }

    static String firstName(String name) {
        String clean = name == null ? "" : name.trim();
        return clean.isEmpty() ? "صاحبي" : clean.split("\\s+")[0];
    }

    static String token() {
        byte[] bytes = new byte[12];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
