package tn.ferraille.feedback;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.ferraille.feedback.FeedbackService.FeedbackCreate;
import tn.ferraille.feedback.FeedbackService.FeedbackSummary;
import tn.ferraille.security.AuthenticatedUser;

/**
 * Collecte des retours d'acheteurs après un contact avec un vendeur.
 */
@RestController
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackService service;

    /**
     * Enregistre le retour d'un acheteur.
     *
     * @param user  utilisateur connecté, s'il y en a un
     * @param body  retour de l'acheteur
     * @param staff en-tête posé par les comptes de l'équipe
     */
    @PostMapping("/api/feedback")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void create(@AuthenticationPrincipal AuthenticatedUser user, @RequestBody FeedbackCreate body,
                       @RequestHeader(value = "X-Ferraille-Staff", required = false) String staff) {
        boolean test = "1".equals(staff) || (user != null && "ADMIN".equals(user.role()));
        service.record(body, test);
    }

    /**
     * Synthèse des retours pour l'administration.
     *
     * @return compteurs et derniers retours
     */
    @GetMapping("/api/admin/feedback")
    public FeedbackSummary summary() {
        return service.summary();
    }
}
