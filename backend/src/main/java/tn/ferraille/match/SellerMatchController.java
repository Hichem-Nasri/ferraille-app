package tn.ferraille.match;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.ferraille.match.SellerMatchService.SuggestedSeller;
import tn.ferraille.security.AuthenticatedUser;

import java.util.List;

/**
 * Mise en relation directe entre l'acheteur d'une demande et les vendeurs de sa marque.
 */
@RestController
@RequestMapping("/api/requests")
@RequiredArgsConstructor
public class SellerMatchController {

    private final SellerMatchService service;

    /**
     * Vendeurs à contacter pour une demande.
     *
     * @param id identifiant de la demande
     * @return vendeurs proposés
     */
    @GetMapping("/{id:\\d+}/sellers")
    public List<SuggestedSeller> sellers(@PathVariable Long id) {
        return service.sellersFor(id);
    }

    /**
     * Trace le contact d'un vendeur depuis une demande.
     *
     * @param user     utilisateur connecté, s'il y en a un
     * @param id       identifiant de la demande
     * @param sellerId identifiant du vendeur
     * @param channel  canal utilisé
     * @param src      source de la visite de l'acheteur
     * @param staff    en-tête posé par les comptes de l'équipe
     */
    @PostMapping("/{id:\\d+}/sellers/{sellerId:\\d+}/contact")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void contact(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id,
                        @PathVariable Long sellerId, @RequestParam(required = false) String channel,
                        @RequestParam(required = false) String src,
                        @RequestHeader(value = "X-Ferraille-Staff", required = false) String staff) {
        boolean test = "1".equals(staff) || (user != null && "ADMIN".equals(user.role()));
        service.recordContact(id, sellerId, channel, src, test);
    }
}
