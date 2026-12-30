package tn.ferraille.match;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.ferraille.match.RequestMatchService.MatchedListing;
import tn.ferraille.match.RequestMatchService.PendingMatch;
import tn.ferraille.security.AuthenticatedUser;

import java.util.List;
import java.util.Map;

/**
 * Annonces qui répondent aux demandes de pièces.
 */
@RestController
@RequiredArgsConstructor
public class RequestMatchController {

    private final RequestMatchService service;

    @GetMapping("/api/requests/{id:\\d+}/matches")
    public List<MatchedListing> forRequest(@PathVariable Long id) {
        return service.forRequest(id);
    }

    @GetMapping("/api/listings/{id:\\d+}/demandes")
    public List<RequestMatchService.WantedForListing> wanted(@AuthenticationPrincipal AuthenticatedUser user,
                                                             @PathVariable Long id) {
        return service.wantedForListing(id, user.id(), "ADMIN".equals(user.role()));
    }

    @GetMapping("/api/admin/matches")
    public List<PendingMatch> pending() {
        return service.pending();
    }

    @PostMapping("/api/admin/matches/{id:\\d+}/notified")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void notified(@PathVariable Long id) {
        service.markNotified(id);
    }

    @PostMapping("/api/admin/matches/rebuild")
    public Map<String, Integer> rebuild() {
        return Map.of("created", service.rebuild());
    }
}
