package tn.ferraille.notification;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.ferraille.common.ApiException;
import tn.ferraille.push.PushService;
import tn.ferraille.security.AuthenticatedUser;

import java.util.List;
import java.util.Map;

/**
 * Notifications du site et messages de l'équipe aux acheteurs.
 */
@RestController
@RequiredArgsConstructor
public class NotificationController {

    /**
     * Message de l'équipe à l'acheteur d'une demande.
     *
     * @param body texte du message
     * @param url  page à ouvrir, facultative
     */
    public record BuyerMessage(@NotBlank @Size(max = 1000) String body, @Size(max = 300) String url) {
    }

    private final NotificationService service;
    private final PushService push;
    private final JdbcTemplate jdbc;

    /**
     * @param user utilisateur connecté
     * @return ses notifications
     */
    @GetMapping("/api/notifications")
    public List<NotificationService.NotificationView> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.list(user.id());
    }

    /**
     * Marque comme lues les notifications qui mènent à la page ouverte.
     *
     * @param user utilisateur connecté, ou {@code null}
     * @param body chemin de la page
     */
    @PostMapping("/api/notifications/page-vue")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void pageSeen(@AuthenticationPrincipal AuthenticatedUser user, @RequestBody Map<String, String> body) {
        service.markPageRead(user == null ? null : user.id(), body == null ? null : body.get("path"));
    }

    /**
     * Marque une notification comme lue.
     *
     * @param user utilisateur connecté
     * @param id   notification
     */
    @PostMapping("/api/notifications/{id:\\d+}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        service.markRead(user.id(), id);
    }

    /**
     * Envoie un message de l'équipe à l'acheteur d'une demande : dans sa boîte sur le site, en notification
     * et par email s'il en a un.
     *
     * @param id   demande
     * @param body message
     * @return les canaux par lesquels l'acheteur peut le recevoir
     */
    @PostMapping("/api/admin/requests/{id:\\d+}/message")
    public Map<String, Boolean> messageBuyer(@PathVariable Long id, @Valid @RequestBody BuyerMessage body) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select u.id,
                       (u.password_hash is not null or u.facebook_id is not null) as account,
                       coalesce(nullif(u.email, ''), u.notify_email) is not null and not u.email_opt_out as email,
                       exists (select 1 from push_subscriptions p where p.user_id = u.id) as notifications
                from part_requests r join users u on u.id = r.user_id where r.id = ?""", id);
        if (rows.isEmpty()) {
            throw ApiException.notFound("Demande introuvable");
        }
        Map<String, Object> buyer = rows.get(0);
        String url = body.url() == null || body.url().isBlank() ? "/messages" : body.url().trim();
        push.notifyUser(((Number) buyer.get("id")).longValue(), "📬 Message de l'équipe Ferraille", body.body().trim(), url);
        return Map.of("compte", Boolean.TRUE.equals(buyer.get("account")),
                "email", Boolean.TRUE.equals(buyer.get("email")),
                "notifications", Boolean.TRUE.equals(buyer.get("notifications")));
    }
}
