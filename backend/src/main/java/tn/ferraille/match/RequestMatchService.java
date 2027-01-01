package tn.ferraille.match;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tn.ferraille.common.ApiException;
import tn.ferraille.listing.ListingPublished;
import tn.ferraille.push.PushService;
import tn.ferraille.seo.Slugs;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Rapproche les nouvelles annonces des demandes de pièces ouvertes et prévient les acheteurs concernés.
 */
@Service
public class RequestMatchService {

    private static final Logger LOG = LoggerFactory.getLogger(RequestMatchService.class);

    public record MatchedListing(Long id, String title, String slug, BigDecimal price, String city, String photo,
                                 boolean strong) {
    }

    public record PendingMatch(Long id, Long requestId, String buyerName, String buyerPhone, String requestCar,
                               String requestText, Long listingId, String listingTitle, String listingSlug,
                               BigDecimal price, String city, boolean strong, Instant createdAt) {
    }

    /**
     * Demande ouverte qui pourrait être servie par une annonce, vue par son vendeur.
     *
     * @param id          demande
     * @param make        marque demandée
     * @param model       modèle demandé
     * @param year        année demandée, ou {@code null}
     * @param description pièce recherchée
     * @param city        ville de l'acheteur
     * @param buyerName   prénom de l'acheteur
     * @param whatsapp    numéro WhatsApp de l'acheteur
     * @param phone       numéro de téléphone de l'acheteur
     * @param createdAt   date de la demande
     * @param samePart    vrai si la pièce demandée correspond à l'annonce, faux si seule la voiture correspond
     */
    public record WantedForListing(Long id, String make, String model, Integer year, String description, String city,
                                   String buyerName, String whatsapp, String phone, Instant createdAt,
                                   boolean samePart) {
    }

    private static final int MAX_WANTED = 12;

    private final JdbcTemplate jdbc;
    private final PushService push;

    public RequestMatchService(JdbcTemplate jdbc, PushService push) {
        this.jdbc = jdbc;
        this.push = push;
    }

    /**
     * Cherche les demandes correspondant à une annonce juste publiée.
     *
     * @param event annonce publiée
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPublished(ListingPublished event) {
        try {
            int found = matchListing(event.listingId(), true);
            if (found > 0) {
                Map<String, Object> l = jdbc.queryForMap("select title from listings where id = ?", event.listingId());
                push.notifyAdmins("🔔 Pièce trouvée pour " + found + " demande" + (found > 1 ? "s" : ""),
                        "« " + l.get("title") + " » : préviens les acheteurs", "/admin?tab=demandes");
            }
        } catch (RuntimeException e) {
            LOG.warn("Rapprochement de l'annonce {} : {}", event.listingId(), e.getMessage());
        }
    }

    /**
     * Rapproche une annonce active des demandes ouvertes des 90 derniers jours.
     *
     * @param listingId    annonce
     * @param notifyBuyers vrai pour envoyer une notification aux acheteurs abonnés
     * @return nombre de nouvelles correspondances
     */
    public int matchListing(Long listingId, boolean notifyBuyers) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select l.id, l.title, coalesce(l.description, '') as description, l.category, l.price, l.city,
                       l.seller_id, f.make, f.model, f.year_from, f.year_to
                from listings l join listing_fits f on f.listing_id = l.id
                where l.id = ? and l.status = 'ACTIVE'""", listingId);
        if (rows.isEmpty()) {
            return 0;
        }
        Map<String, Object> listing = rows.get(0);
        String listText = listing.get("title") + " " + listing.get("description");
        Long sellerId = ((Number) listing.get("seller_id")).longValue();
        List<Map<String, Object>> requests = jdbc.queryForList("""
                select r.id, r.user_id, r.make, r.model, r.year, r.category, r.description
                from part_requests r
                where r.status = 'OPEN' and r.created_at > now() - interval '90 days' and r.user_id <> ?
                  and lower(r.make) in (select lower(f.make) from listing_fits f where f.listing_id = ?)""",
                sellerId, listingId);
        int created = 0;
        for (Map<String, Object> r : requests) {
            RequestMatching.Verdict best = RequestMatching.Verdict.NONE;
            for (Map<String, Object> fit : rows) {
                RequestMatching.Verdict v = RequestMatching.compare(
                        (String) r.get("make"), (String) r.get("model"), integer(r.get("year")), (String) r.get("category"),
                        (String) r.get("description"), (String) fit.get("make"), (String) fit.get("model"),
                        integer(fit.get("year_from")), integer(fit.get("year_to")), (String) listing.get("category"), listText);
                if (v.ordinal() > best.ordinal()) {
                    best = v;
                }
            }
            if (best != RequestMatching.Verdict.STRONG) {
                continue;
            }
            int inserted = jdbc.update("""
                    insert into request_matches (request_id, listing_id, strong) values (?, ?, true)
                    on conflict (request_id, listing_id) do nothing""",
                    r.get("id"), listingId);
            if (inserted == 0) {
                continue;
            }
            created++;
            if (notifyBuyers) {
                String title = String.valueOf(listing.get("title"));
                push.notifyUser(((Number) r.get("user_id")).longValue(), "🔧 Une pièce pour ta " + r.get("make") + " " + r.get("model"),
                        title + (listing.get("price") == null ? "" : " – " + ((BigDecimal) listing.get("price")).stripTrailingZeros().toPlainString() + " DT"),
                        "/piece/" + listingId + "/" + Slugs.of(title));
            }
        }
        return created;
    }

    /**
     * Cherche, dès sa publication, les annonces actives qui répondent à une demande, pour les montrer tout de suite
     * à l'acheteur.
     *
     * @param requestId demande juste publiée
     * @return nombre de nouvelles correspondances
     */
    public int matchRequest(Long requestId) {
        List<Map<String, Object>> found = jdbc.queryForList("""
                select id, user_id, make, model, year, category, description from part_requests
                where id = ? and status = 'OPEN'""", requestId);
        if (found.isEmpty()) {
            return 0;
        }
        Map<String, Object> r = found.get(0);
        List<Map<String, Object>> fits = jdbc.queryForList("""
                select l.id, l.title, coalesce(l.description, '') as description, l.category,
                       f.make, f.model, f.year_from, f.year_to
                from listings l join listing_fits f on f.listing_id = l.id
                where l.status = 'ACTIVE' and l.seller_id <> ? and lower(f.make) = lower(?)
                order by l.created_at desc limit 2000""", r.get("user_id"), r.get("make"));
        java.util.Set<Long> strong = new java.util.LinkedHashSet<>();
        for (Map<String, Object> f : fits) {
            Long listingId = ((Number) f.get("id")).longValue();
            if (strong.contains(listingId)) {
                continue;
            }
            RequestMatching.Verdict v = RequestMatching.compare(
                    (String) r.get("make"), (String) r.get("model"), integer(r.get("year")), (String) r.get("category"),
                    (String) r.get("description"), (String) f.get("make"), (String) f.get("model"),
                    integer(f.get("year_from")), integer(f.get("year_to")), (String) f.get("category"),
                    f.get("title") + " " + f.get("description"));
            if (v == RequestMatching.Verdict.STRONG) {
                strong.add(listingId);
            }
        }
        int created = 0;
        for (Long listingId : strong) {
            created += jdbc.update("""
                    insert into request_matches (request_id, listing_id, strong) values (?, ?, true)
                    on conflict (request_id, listing_id) do nothing""", requestId, listingId);
        }
        if (created > 0) {
            push.notifyAdmins("🔧 Demande #" + requestId + " : " + created + " annonce" + (created > 1 ? "s" : "") + " déjà en ligne",
                    r.get("make") + " " + r.get("model") + " · " + r.get("description"), "/admin?tab=demandes");
        }
        return created;
    }

    /**
     * Liste, pour le vendeur d'une annonce, les demandes ouvertes qu'il pourrait servir : d'abord celles qui
     * cherchent la même pièce, puis celles qui cherchent une autre pièce pour la même voiture.
     *
     * @param listingId annonce
     * @param userId    utilisateur connecté
     * @param admin     vrai si l'utilisateur est administrateur
     * @return au plus douze demandes joignables
     */
    public List<WantedForListing> wantedForListing(Long listingId, Long userId, boolean admin) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select l.title, coalesce(l.description, '') as description, l.category, l.seller_id, l.status,
                       f.make, f.model, f.year_from, f.year_to
                from listings l left join listing_fits f on f.listing_id = l.id
                where l.id = ?""", listingId);
        if (rows.isEmpty()) {
            throw ApiException.notFound("Annonce introuvable");
        }
        Map<String, Object> listing = rows.get(0);
        Long sellerId = ((Number) listing.get("seller_id")).longValue();
        if (!admin && !sellerId.equals(userId)) {
            throw ApiException.forbidden("Cette annonce n'est pas à toi");
        }
        if (!"ACTIVE".equals(listing.get("status")) || listing.get("make") == null) {
            return List.of();
        }
        String listText = listing.get("title") + " " + listing.get("description");
        List<Map<String, Object>> requests = jdbc.queryForList("""
                select r.id, r.make, r.model, r.year, r.category, r.description, r.city, r.created_at,
                       u.full_name, nullif(u.whatsapp, '') as whatsapp, nullif(u.phone, '') as phone
                from part_requests r join users u on u.id = r.user_id
                where r.status = 'OPEN' and r.created_at > now() - interval '90 days' and r.user_id <> ?
                  and (coalesce(u.whatsapp, '') <> '' or coalesce(u.phone, '') <> '')
                  and lower(r.make) in (select lower(f.make) from listing_fits f where f.listing_id = ?)
                order by r.created_at desc limit 200""", sellerId, listingId);
        List<WantedForListing> same = new java.util.ArrayList<>();
        List<WantedForListing> car = new java.util.ArrayList<>();
        for (Map<String, Object> r : requests) {
            boolean carMatch = false;
            boolean partMatch = false;
            for (Map<String, Object> fit : rows) {
                if (!RequestMatching.normalize((String) r.get("make")).equals(RequestMatching.normalize((String) fit.get("make")))
                        || !RequestMatching.modelMatches((String) r.get("model"), (String) fit.get("model"))
                        || !RequestMatching.yearMatches(integer(r.get("year")), integer(fit.get("year_from")), integer(fit.get("year_to")))) {
                    continue;
                }
                carMatch = true;
                if (RequestMatching.compare((String) r.get("make"), (String) r.get("model"), integer(r.get("year")),
                        (String) r.get("category"), (String) r.get("description"), (String) fit.get("make"),
                        (String) fit.get("model"), integer(fit.get("year_from")), integer(fit.get("year_to")),
                        (String) listing.get("category"), listText) == RequestMatching.Verdict.STRONG) {
                    partMatch = true;
                }
            }
            if (!carMatch) {
                continue;
            }
            WantedForListing w = new WantedForListing(((Number) r.get("id")).longValue(), (String) r.get("make"),
                    (String) r.get("model"), integer(r.get("year")), (String) r.get("description"), (String) r.get("city"),
                    firstName((String) r.get("full_name")), (String) r.get("whatsapp"), (String) r.get("phone"),
                    instant((Timestamp) r.get("created_at")), partMatch);
            (partMatch ? same : car).add(w);
        }
        List<WantedForListing> result = new java.util.ArrayList<>(same);
        result.addAll(car);
        return result.size() > MAX_WANTED ? result.subList(0, MAX_WANTED) : result;
    }

    static String firstName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "Acheteur";
        }
        return fullName.trim().split("\\s+")[0];
    }

    /**
     * Rapproche toutes les annonces actives des demandes ouvertes, sans notification.
     *
     * @return nombre de nouvelles correspondances
     */
    public int rebuild() {
        prune();
        List<Long> ids = jdbc.queryForList("select id from listings where status = 'ACTIVE' order by id", Long.class);
        int total = 0;
        for (Long id : ids) {
            total += matchListing(id, false);
        }
        return total;
    }

    /**
     * Supprime au démarrage les correspondances qui ne respectent plus les règles actuelles.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void pruneOnStartup() {
        try {
            int removed = prune();
            if (removed > 0) {
                LOG.info("Correspondances retirées car la pièce ne correspond pas : {}", removed);
            }
        } catch (RuntimeException e) {
            LOG.warn("Nettoyage des correspondances : {}", e.getMessage());
        }
    }

    /**
     * Supprime les correspondances dont la voiture ou la pièce ne correspond plus.
     *
     * @return nombre de correspondances supprimées
     */
    public int prune() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select m.id, r.make as r_make, r.model as r_model, r.year as r_year, r.category as r_category,
                       r.description as r_text, f.make as f_make, f.model as f_model, f.year_from, f.year_to,
                       l.category as l_category, l.title || ' ' || coalesce(l.description, '') as l_text
                from request_matches m
                join part_requests r on r.id = m.request_id
                join listings l on l.id = m.listing_id
                left join listing_fits f on f.listing_id = l.id""");
        Map<Long, Boolean> keep = new HashMap<>();
        for (Map<String, Object> row : rows) {
            Long id = ((Number) row.get("id")).longValue();
            boolean strong = RequestMatching.compare((String) row.get("r_make"), (String) row.get("r_model"),
                    integer(row.get("r_year")), (String) row.get("r_category"), (String) row.get("r_text"),
                    (String) row.get("f_make"), (String) row.get("f_model"), integer(row.get("year_from")),
                    integer(row.get("year_to")), (String) row.get("l_category"), (String) row.get("l_text"))
                    == RequestMatching.Verdict.STRONG;
            keep.merge(id, strong, Boolean::logicalOr);
        }
        int removed = 0;
        for (Map.Entry<Long, Boolean> e : keep.entrySet()) {
            if (!e.getValue()) {
                removed += jdbc.update("delete from request_matches where id = ?", e.getKey());
            }
        }
        return removed;
    }

    /**
     * Liste les annonces qui répondent à une demande.
     *
     * @param requestId demande
     * @return annonces actives correspondantes, les plus pertinentes d'abord
     */
    public List<MatchedListing> forRequest(Long requestId) {
        return jdbc.query("""
                select l.id, l.title, l.price, l.city, m.strong,
                       (select p.url from listing_photos p where p.listing_id = l.id order by p.position limit 1) as photo
                from request_matches m join listings l on l.id = m.listing_id
                where m.request_id = ? and m.strong and l.status = 'ACTIVE'
                order by m.strong desc, m.created_at desc limit 6""",
                (rs, i) -> new MatchedListing(rs.getLong("id"), rs.getString("title"), Slugs.of(rs.getString("title")),
                        rs.getBigDecimal("price"), rs.getString("city"), rs.getString("photo"), rs.getBoolean("strong")),
                requestId);
    }

    /**
     * Liste les correspondances dont l'acheteur n'a pas encore été prévenu.
     *
     * @return correspondances en attente, les plus récentes d'abord
     */
    public List<PendingMatch> pending() {
        return jdbc.query("""
                select m.id, m.request_id, u.full_name, coalesce(nullif(u.whatsapp, ''), u.phone) as phone,
                       r.make || ' ' || r.model || coalesce(' ' || r.year, '') as car, r.description,
                       l.id as listing_id, l.title, l.price, l.city, m.strong, m.created_at
                from request_matches m
                join part_requests r on r.id = m.request_id
                join users u on u.id = r.user_id
                join listings l on l.id = m.listing_id
                where m.notified_at is null and m.strong and r.status = 'OPEN' and l.status = 'ACTIVE'
                order by m.strong desc, m.created_at desc limit 100""",
                (rs, i) -> new PendingMatch(rs.getLong("id"), rs.getLong("request_id"), rs.getString("full_name"),
                        rs.getString("phone"), rs.getString("car"), rs.getString("description"), rs.getLong("listing_id"),
                        rs.getString("title"), Slugs.of(rs.getString("title")), rs.getBigDecimal("price"),
                        rs.getString("city"), rs.getBoolean("strong"), instant(rs.getTimestamp("created_at"))));
    }

    /**
     * Note que l'acheteur a été prévenu.
     *
     * @param id correspondance
     */
    public void markNotified(Long id) {
        jdbc.update("update request_matches set notified_at = now() where id = ?", id);
    }

    private static Integer integer(Object value) {
        return value == null ? null : ((Number) value).intValue();
    }

    private static Instant instant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
