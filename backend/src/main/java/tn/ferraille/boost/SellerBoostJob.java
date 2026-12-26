package tn.ferraille.boost;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Met « à la une » les annonces actives des vendeurs boostés tant que leur boost court, y compris celles publiées
 * pendant le boost, puis les retire de la une à son expiration. Seules les annonces mises en avant par le boost
 * sont retirées : une mise à la une décidée par l'administrateur reste en place.
 */
@Component
public class SellerBoostJob {

    private static final Logger log = LoggerFactory.getLogger(SellerBoostJob.class);

    private final JdbcTemplate jdbc;

    public SellerBoostJob(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @param boostUntil fin du boost du vendeur, éventuellement absente
     * @param now        l'instant présent
     * @return vrai si le boost du vendeur court encore
     */
    static boolean active(Instant boostUntil, Instant now) {
        return boostUntil != null && boostUntil.isAfter(now);
    }

    /**
     * Applique et retire les mises en avant selon les boosts en cours.
     */
    @Scheduled(fixedDelayString = "PT10M", initialDelayString = "PT1M")
    @Transactional
    public void run() {
        int on = jdbc.update("""
                update listings l set featured = true, boosted = true
                from users u
                where u.id = l.seller_id and u.boost_until > now()
                  and l.status = 'ACTIVE' and not l.featured""");
        int off = jdbc.update("""
                update listings l set featured = false, boosted = false
                from users u
                where u.id = l.seller_id and l.boosted
                  and (u.boost_until is null or u.boost_until <= now() or l.status <> 'ACTIVE')""");
        if (on + off > 0) {
            log.info("BOOST vendeurs : {} annonce(s) mises à la une, {} retirée(s)", on, off);
        }
    }
}
