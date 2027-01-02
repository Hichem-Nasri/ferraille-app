package tn.ferraille.dispo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Page ouverte par le vendeur depuis le point hebdomadaire WhatsApp pour indiquer ses pièces vendues.
 */
@RestController
public class AvailabilityController {

    /**
     * Réponse pour une pièce.
     *
     * @param sold {@code true} si la pièce est vendue
     * @param via  {@code true} si la vente s'est faite grâce à Ferraille
     */
    public record AnswerBody(boolean sold, Boolean via) {
    }

    private final AvailabilityCheck service;

    public AvailabilityController(AvailabilityCheck service) {
        this.service = service;
    }

    @GetMapping("/api/dispo/{token}")
    public AvailabilityCheck.View view(@PathVariable String token) {
        return service.view(token);
    }

    @PostMapping("/api/dispo/{token}/{listingId}")
    public AvailabilityCheck.View answer(@PathVariable String token, @PathVariable long listingId, @RequestBody AnswerBody body) {
        return service.answer(token, listingId, body != null && body.sold(), body == null ? null : body.via());
    }
}
