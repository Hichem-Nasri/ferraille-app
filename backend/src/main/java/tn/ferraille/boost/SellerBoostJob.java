package tn.ferraille.boost;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.ferraille.mail.EmailService;

/**
 * Met « à la une » les annonces actives des vendeurs boostés tant que leur boost court, y compris celles publiées
 * pendant le boost, puis les retire de la une à son expiration. Seules les annonces mises en avant par le boost
 * sont retirées : une mise à la une décidée par l'administrateur reste en place.
 */
@Component
public class SellerBoostJob {

    private static final Logger log = LoggerFactory.getLogger(SellerBoostJob.class);

    static final int DEFAULT_DAYS = 14;

    private final JdbcTemplate jdbc;
    private final EmailService email;

    public SellerBoostJob(JdbcTemplate jdbc, EmailService email) {
        this.jdbc = jdbc;
        this.email = email;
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

    /**
     * Envoie l'email de remerciement aux vendeurs boostés qui ne l'ont pas encore reçu pour ce boost.
     */
    @Scheduled(fixedDelayString = "PT10M", initialDelayString = "PT3M")
    public void thank() {
        for (Long sellerId : jdbc.queryForList("""
                select u.id from users u
                where u.boost_until > now()
                  and not exists (select 1 from email_log e where e.user_id = u.id and e.url = '/boost'
                                  and e.created_at > now() - interval '13 days')""", Long.class)) {
            try {
                String status = email.sendBoostThanks(sellerId, DEFAULT_DAYS);
                if (!"SANS_EMAIL".equals(status) && !"DESABONNE".equals(status)) {
                    log.info("BOOST remerciement vendeur {} : {}", sellerId, status);
                }
            } catch (RuntimeException e) {
                log.warn("BOOST remerciement impossible pour le vendeur {}: {}", sellerId, e.getMessage());
            }
        }
    }
}
