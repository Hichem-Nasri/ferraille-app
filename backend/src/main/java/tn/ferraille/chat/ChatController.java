package tn.ferraille.chat;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.ferraille.chat.ChatService.AdminConversation;
import tn.ferraille.chat.ChatService.ConversationSummary;
import tn.ferraille.chat.ChatService.ConversationView;
import tn.ferraille.chat.ChatService.PostRequest;
import tn.ferraille.chat.ChatService.StartRequest;
import tn.ferraille.chat.ChatService.Started;
import tn.ferraille.security.AuthenticatedUser;

import java.util.List;

/**
 * API du tchat acheteur ↔ vendeur.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService service;

    @PostMapping("/listings/{id:\\d+}/conversations")
    @ResponseStatus(HttpStatus.CREATED)
    public Started start(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id,
                         @Valid @RequestBody StartRequest body,
                         @RequestHeader(value = "X-Ferraille-Staff", required = false) String staff) {
        boolean test = "1".equals(staff) || (user != null && "ADMIN".equals(user.role()));
        return service.start(id, user, body, test);
    }

    @GetMapping("/conversations/{id:\\d+}")
    public ConversationView view(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id,
                                 @RequestParam(value = "k", required = false) String token) {
        return service.view(id, token, user);
    }

    @PostMapping("/conversations/{id:\\d+}/messages")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void post(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id,
                     @RequestParam(value = "k", required = false) String token, @Valid @RequestBody PostRequest body) {
        service.post(id, token, user, body);
    }

    @PostMapping("/conversations/{id:\\d+}/sold")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sold(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id,
                     @RequestParam(value = "k", required = false) String token) {
        service.sold(id, token, user);
    }

    @PostMapping("/conversations/{id:\\d+}/escalate")
    public ChatService.Escalation escalate(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id,
                                           @RequestParam(value = "k", required = false) String token) {
        return service.escalate(id, token, user);
    }

        @GetMapping("/my/conversations")
    public List<ConversationSummary> mine(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.forSeller(user.id());
    }

    @GetMapping("/admin/conversations")
    public List<AdminConversation> admin() {
        return service.forAdmin();
    }

    @PostMapping("/admin/conversations/{id:\\d+}/link-sent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void linkSent(@PathVariable Long id) {
        service.linkSent(id);
    }
}
