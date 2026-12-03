package tn.ferraille.push;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.ferraille.security.AuthenticatedUser;

import java.util.Map;

@RestController
@RequestMapping("/api/push")
@RequiredArgsConstructor
public class PushController {

    public record EndpointBody(@NotBlank @Size(max = 1000) String endpoint) {
    }

    public record GuestBody(@NotBlank @Size(max = 1000) String endpoint, @Size(max = 64) String publishToken,
                            @Size(max = 64) String dispatchToken) {
    }

    private final PushService push;

    @PostMapping("/subscribe-guest")
    public ResponseEntity<Void> subscribeGuest(@Valid @RequestBody GuestBody body) {
        if (!body.endpoint().startsWith("https://")) {
            return ResponseEntity.badRequest().build();
        }
        Long userId = push.sellerForToken(body.publishToken(), body.dispatchToken());
        if (userId == null) {
            return ResponseEntity.notFound().build();
        }
        push.subscribe(userId, body.endpoint());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/key")
    public Map<String, String> key() {
        return Map.of("key", push.publicKey());
    }

    @GetMapping("/status")
    public Map<String, Boolean> status(@AuthenticationPrincipal AuthenticatedUser user) {
        return Map.of("subscribed", push.isSubscribed(user.id()));
    }

    @PostMapping("/subscribe")
    public ResponseEntity<Void> subscribe(@AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody EndpointBody body) {
        if (!body.endpoint().startsWith("https://")) {
            return ResponseEntity.badRequest().build();
        }
        push.subscribe(user.id(), body.endpoint());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/unsubscribe")
    public ResponseEntity<Void> unsubscribe(@Valid @RequestBody EndpointBody body) {
        push.unsubscribe(body.endpoint());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/inbox")
    public ResponseEntity<PushService.Inbox> inbox(@Valid @RequestBody EndpointBody body) {
        PushService.Inbox inbox = push.inbox(body.endpoint());
        return inbox == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(inbox);
    }
}
