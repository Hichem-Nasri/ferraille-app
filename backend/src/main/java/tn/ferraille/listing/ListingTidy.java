package tn.ferraille.listing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tn.ferraille.push.PushService;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Nettoyage automatique des annonces actives : corrige les titres et archive les doublons d'un même vendeur.
 * Chaque changement est journalisé dans {@code listing_cleanups} et le vendeur est prévenu.
 */
@Service
public class ListingTidy {

    private static final Logger LOG = LoggerFactory.getLogger(ListingTidy.class);

    /**
     * Résultat d'un passage.
     *
     * @param titles     titres corrigés
     * @param duplicates annonces archivées comme doublons
     */
    public record Report(int titles, int duplicates) {
    }

    private final JdbcTemplate jdbc;
    private final PushService push;

    public ListingTidy(JdbcTemplate jdbc, PushService push) {
        this.jdbc = jdbc;
        this.push = push;
    }

    /**
     * Passage automatique toutes les heures.
     */
    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT6M")
    public void scheduled() {
        try {
            Report r = run();
            if (r.titles() + r.duplicates() > 0) {
                LOG.info("NETTOYAGE {} titres corrigés, {} doublons archivés", r.titles(), r.duplicates());
                push.notifyAdmins("🧹 Nettoyage des annonces", r.titles() + " titre(s) corrigé(s), " + r.duplicates()
                        + " doublon(s) archivé(s)", "/admin");
            }
        } catch (RuntimeException e) {
            LOG.warn("NETTOYAGE impossible : {}", e.getMessage());
        }
    }

    /**
     * Corrige les titres puis archive les doublons.
     *
     * @return le nombre de changements
     */
    public Report run() {
        Map<Long, List<String>> notes = new HashMap<>();
        int titles = fixTitles(notes);
        int duplicates = archiveDuplicates(notes);
        notes.forEach((sellerId, lines) -> push.notifyUser(sellerId, "🧹 Tes annonces ont été améliorées",
                String.join(" · ", lines.subList(0, Math.min(3, lines.size()))) + (lines.size() > 3 ? " …" : ""), "/mes-annonces"));
        return new Report(titles, duplicates);
    }

    private int fixTitles(Map<Long, List<String>> notes) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select l.id, l.title, l.seller_id,
                       (select f.make from listing_fits f where f.listing_id = l.id order by f.make limit 1) as make,
                       (select f.model from listing_fits f where f.listing_id = l.id order by f.make limit 1) as model
                from listings l where l.status = 'ACTIVE'""");
        int changed = 0;
        for (Map<String, Object> r : rows) {
            String before = (String) r.get("title");
            String after = TitleRules.clean(before, (String) r.get("make"), (String) r.get("model"));
            if (after == null || after.isBlank() || after.equals(before)) {
                continue;
            }
            Long id = ((Number) r.get("id")).longValue();
            if (jdbc.update("update listings set title = ?, updated_at = now() where id = ? and title = ?", after, id, before) == 1) {
                jdbc.update("insert into listing_cleanups (listing_id, kind, before, after) values (?, 'TITRE', ?, ?)", id, before, after);
                if (!repaired(id, after)) {
                    notes.computeIfAbsent(((Number) r.get("seller_id")).longValue(), k -> new ArrayList<>()).add("« " + after + " »");
                }
                changed++;
            }
        }
        return changed;
    }

    private int archiveDuplicates(Map<Long, List<String>> notes) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select l.id, l.seller_id, l.title, l.price, l.created_at, length(coalesce(l.description, '')) as desc_len, coalesce(l.description, '') as description,
                       (select count(*) from listing_photos p where p.listing_id = l.id) as photos,
                       (select string_agg(lower(f.make) || '/' || lower(f.model), ',' order by f.make, f.model) from listing_fits f where f.listing_id = l.id) as fits
                from listings l where l.status = 'ACTIVE' order by l.seller_id, l.id""");
        Map<String, List<Map<String, Object>>> groups = new LinkedHashMap<>();
        for (Map<String, Object> r : rows) {
            String key = r.get("seller_id") + "|" + TitleRules.key((String) r.get("title")) + "|"
                    + Objects.toString(r.get("price") == null ? null : ((java.math.BigDecimal) r.get("price")).stripTrailingZeros().toPlainString())
                    + "|" + Objects.toString(r.get("fits")) + "|" + descriptionKey((String) r.get("description"));
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(r);
        }
        int archived = 0;
        for (List<Map<String, Object>> group : groups.values()) {
            if (group.size() < 2) {
                continue;
            }
            Map<String, Object> keep = group.get(0);
            for (Map<String, Object> r : group) {
                if (score(r) > score(keep) || score(r) == score(keep) && ((Number) r.get("id")).longValue() > ((Number) keep.get("id")).longValue()) {
                    keep = r;
                }
            }
            Long keepId = ((Number) keep.get("id")).longValue();
            for (Map<String, Object> r : group) {
                Long id = ((Number) r.get("id")).longValue();
                if (id.equals(keepId)) {
                    continue;
                }
                if (jdbc.update("update listings set status = 'ARCHIVED', updated_at = now() where id = ? and status = 'ACTIVE'", id) == 1) {
                    jdbc.update("insert into listing_cleanups (listing_id, kind, before, after) values (?, 'DOUBLON', ?, ?)",
                            id, r.get("title"), "gardée : #" + keepId);
                    notes.computeIfAbsent(((Number) r.get("seller_id")).longValue(), k -> new ArrayList<>())
                            .add("doublon retiré : « " + r.get("title") + " »");
                    archived++;
                }
            }
        }
        return archived;
    }

    private boolean repaired(Long id, String after) {
        Integer n = jdbc.queryForObject("select count(*) from listing_cleanups where listing_id = ? and kind = 'TITRE' and created_at < now() - interval '1 minute'",
                Integer.class, id);
        return n != null && n > 1;
    }

    static String descriptionKey(String description) {
        String k = TitleRules.key(description);
        return k.length() > 80 ? k.substring(0, 80) : k;
    }

    private static long score(Map<String, Object> r) {
        return ((Number) r.get("photos")).longValue() * 1000 + Math.min(((Number) r.get("desc_len")).longValue(), 999);
    }
}
