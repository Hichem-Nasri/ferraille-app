package tn.ferraille.commande;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.ferraille.security.AuthenticatedUser;

import java.util.List;

/**
 * Commandes de pièces : création par l'acheteur, pages de suivi de l'acheteur et du vendeur, liste de l'administration.
 */
@RestController
public class OrderRequestController {

    /**
     * Réponse du vendeur.
     *
     * @param action {@code ACCEPT}, {@code REFUSE} ou {@code SOLD}
     * @param mode   le mode de remise retenu
     */
    public record SellerAnswer(String action, String mode) {
    }

    /**
     * Réponse de l'acheteur.
     *
     * @param action {@code RECEIVED}, {@code NOT_RECEIVED} ou {@code CANCEL}
     */
    public record BuyerAnswer(String action) {
    }

    private final OrderRequestService service;

    public OrderRequestController(OrderRequestService service) {
        this.service = service;
    }

    @PostMapping("/api/commandes")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderRequestService.Created create(@AuthenticationPrincipal AuthenticatedUser user,
                                              @RequestBody OrderRequestService.CreateRequest body,
                                              @RequestHeader(value = "X-Ferraille-Staff", required = false) String staff) {
        boolean test = "1".equals(staff) || (user != null && "ADMIN".equals(user.role()));
        return service.create(body, user == null ? null : user.id(), test);
    }

    @GetMapping("/api/commandes/{token}")
    public OrderRequestService.View buyer(@PathVariable String token) {
        return service.buyerView(token);
    }

    @PostMapping("/api/commandes/{token}")
    public OrderRequestService.View buyerAnswer(@PathVariable String token, @RequestBody BuyerAnswer body) {
        return service.buyerAnswer(token, body == null ? null : body.action());
    }

    @GetMapping("/api/commandes/v/{token}")
    public OrderRequestService.View seller(@PathVariable String token) {
        return service.sellerView(token);
    }

    @PostMapping("/api/commandes/v/{token}")
    public OrderRequestService.View sellerAnswer(@PathVariable String token, @RequestBody SellerAnswer body) {
        return service.sellerAnswer(token, body == null ? null : body.action(), body == null ? null : body.mode());
    }

    @GetMapping("/api/admin/commandes")
    public List<OrderRequestService.AdminRow> admin() {
        return service.adminList();
    }
}
