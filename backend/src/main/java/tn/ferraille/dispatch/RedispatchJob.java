package tn.ferraille.dispatch;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Tâche planifiée qui garantit qu'aucune demande en cours ne se perd : toutes les 15 minutes,
 * chaque demande ouverte est envoyée dans la messagerie des vendeurs concernés qui ne l'ont pas encore.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedispatchJob {

    private final DispatchService dispatchService;

    /**
     * Renvoie les demandes ouvertes aux nouveaux vendeurs concernés.
     */
    @Scheduled(fixedDelayString = "PT15M", initialDelayString = "PT1M")
    public void run() {
        try {
            int sent = dispatchService.redispatchOpen();
            if (sent > 0) {
                log.info("DISPATCH auto : {} nouvel(s) envoi(s) de demandes en cours", sent);
            }
            dispatchService.catchUpWhatsApp();
        } catch (RuntimeException e) {
            log.warn("DISPATCH auto impossible : {}", e.getMessage());
        }
    }
}
