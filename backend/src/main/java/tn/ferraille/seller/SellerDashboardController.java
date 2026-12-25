package tn.ferraille.seller;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.ferraille.dispatch.DispatchService;
import tn.ferraille.security.AuthenticatedUser;

/**
 * Résumé de la semaine affiché en haut de l'espace vendeur.
 */
@RestController
@RequiredArgsConstructor
public class SellerDashboardController {

    private final JdbcTemplate jdbc;
    private final DispatchService dispatchService;

    /**
     * Chiffres des 7 derniers jours sur les pièces du vendeur connecté.
     *
     * @param viewsWeek      visites des fiches de ses pièces
     * @param contactsWeek   clics pour le contacter depuis ses pièces
     * @param pendingRequests demandes de clients en attente de sa réponse
     * @param activeListings pièces en ligne
     */
    public record Dashboard(long viewsWeek, long contactsWeek, long pendingRequests, long activeListings) {
    }

    /**
     * @param user vendeur connecté
     * @return le résumé de sa semaine
     */
    @GetMapping("/api/me/tableau")
    public Dashboard dashboard(@AuthenticationPrincipal AuthenticatedUser user) {
        Long views = jdbc.queryForObject("""
                select count(*) from page_visits v
                where v.created_at > now() - interval '7 days' and v.path like '/piece/%'
                  and split_part(v.path, '/', 3) in (select id::text from listings where seller_id = ?)""", Long.class, user.id());
        Long contacts = jdbc.queryForObject("""
                select count(*) from contact_events e join listings l on l.id = e.listing_id
                where l.seller_id = ? and e.created_at > now() - interval '7 days'""", Long.class, user.id());
        Long active = jdbc.queryForObject(
                "select count(*) from listings where seller_id = ? and status = 'ACTIVE'", Long.class, user.id());
        return new Dashboard(views == null ? 0 : views, contacts == null ? 0 : contacts,
                dispatchService.pendingForSeller(user.id()), active == null ? 0 : active);
    }
}
