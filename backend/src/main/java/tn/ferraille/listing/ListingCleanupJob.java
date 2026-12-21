package tn.ferraille.listing;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Applique {@link ListingCleanup} aux annonces déjà publiées au démarrage de l'application : retire les numéros de
 * téléphone des titres et descriptions, et remplace les prix de remplissage par « Prix à discuter ». Sans effet sur
 * une annonce déjà propre.
 */
@Component
public class ListingCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(ListingCleanupJob.class);

    private final JdbcTemplate jdbc;

    public ListingCleanupJob(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Nettoie les annonces au démarrage. Ne lève jamais d'exception.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void run() {
        try {
            int changed = 0;
            List<Map<String, Object>> rows = jdbc.queryForList("select id, title, description, price from listings");
            for (Map<String, Object> row : rows) {
                String title = (String) row.get("title");
                String description = (String) row.get("description");
                BigDecimal price = (BigDecimal) row.get("price");
                String newTitle = ListingCleanup.withoutPhones(title);
                String newDescription = ListingCleanup.withoutPhones(description);
                boolean placeholder = ListingCleanup.isPlaceholderPrice(price);
                if (!Objects.equals(title, newTitle) || !Objects.equals(description, newDescription) || placeholder) {
                    jdbc.update("update listings set title = ?, description = ?, price = ? where id = ?",
                            newTitle, newDescription, placeholder ? null : price, row.get("id"));
                    changed++;
                }
            }
            log.info("NETTOYAGE ANNONCES : {} annonces corrigées", changed);
        } catch (RuntimeException e) {
            log.warn("NETTOYAGE ANNONCES impossible : {}", e.getMessage());
        }
    }
}
