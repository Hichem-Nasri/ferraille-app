package tn.ferraille.followup;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lien envoyé à l'acheteur pour savoir s'il a acheté la pièce.
 */
@RestController
public class SaleFollowUpController {

    public record AnswerBody(String answer) {
    }

    private final SaleFollowUpService service;

    public SaleFollowUpController(SaleFollowUpService service) {
        this.service = service;
    }

    @GetMapping("/api/suivi/{token}")
    public SaleFollowUpService.FollowUpView view(@PathVariable String token) {
        return service.view(token);
    }

    @PostMapping("/api/suivi/{token}")
    public SaleFollowUpService.FollowUpView answer(@PathVariable String token, @RequestBody AnswerBody body) {
        return service.answer(token, body == null ? null : body.answer());
    }

    /**
     * Relance chaque heure les acheteurs dont la mise en contact date de deux jours.
     */
    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT5M")
    public void relancer() {
        try {
            service.sendDue();
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(SaleFollowUpController.class).warn("SUIVI ventes : {}", e.getMessage());
        }
    }
}
