package tn.ferraille.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Envoie chaque lundi matin, heure de Tunis, le bilan de la semaine aux vendeurs qui ont un email.
 */
@Component
public class WeeklyReportJob {

    private static final Logger log = LoggerFactory.getLogger(WeeklyReportJob.class);

    private final EmailService email;

    public WeeklyReportJob(EmailService email) {
        this.email = email;
    }

    /**
     * Envoie les bilans de la semaine. Ne lève jamais d'exception.
     */
    @Scheduled(cron = "0 0 9 * * MON", zone = "Africa/Tunis")
    public void run() {
        try {
            log.info("BILAN SEMAINE : {} vendeurs", email.sendWeeklyReports());
        } catch (RuntimeException e) {
            log.warn("BILAN SEMAINE impossible : {}", e.getMessage());
        }
    }

    /**
     * Rappelle chaque matin aux inscrits récents sans pièce qu'ils peuvent publier. Ne lève jamais d'exception.
     */
    @Scheduled(cron = "0 30 10 * * *", zone = "Africa/Tunis")
    public void firstListing() {
        try {
            log.info("RAPPEL PREMIERE PIECE : {} inscrits", email.sendFirstListingReminders());
        } catch (RuntimeException e) {
            log.warn("RAPPEL PREMIERE PIECE impossible : {}", e.getMessage());
        }
    }
}
