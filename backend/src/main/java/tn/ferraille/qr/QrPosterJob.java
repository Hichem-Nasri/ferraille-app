package tn.ferraille.qr;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.ferraille.mail.EmailService;

import java.util.List;

/**
 * Envoie les affiches QR des vendeurs mis dans la file {@code qr_poster_queue}, quelques-uns à la fois.
 */
@Component
@RequiredArgsConstructor
public class QrPosterJob {

    private static final Logger log = LoggerFactory.getLogger(QrPosterJob.class);

    private final JdbcTemplate jdbc;
    private final EmailService emailService;

    /**
     * Traite les vendeurs en attente dans la file, au plus 20 par passage.
     */
    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT2M")
    public void run() {
        if (!emailService.enabled()) {
            return;
        }
        List<Long> pending = jdbc.queryForList(
                "select seller_id from qr_poster_queue where sent_at is null order by created_at limit 20", Long.class);
        for (Long sellerId : pending) {
            String status;
            try {
                status = emailService.sendQrPoster(sellerId);
            } catch (RuntimeException e) {
                log.warn("Affiche QR impossible pour le vendeur {}: {}", sellerId, e.getMessage());
                status = "ERREUR";
            }
            jdbc.update("update qr_poster_queue set sent_at = now(), status = ? where seller_id = ?", status, sellerId);
            try {
                Thread.sleep(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
