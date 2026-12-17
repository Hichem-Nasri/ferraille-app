package tn.ferraille.whatsapp;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class WhatsAppController {

    public record ReplyRequest(@NotBlank @Size(max = 4000) String text) {
    }

    private final WhatsAppInboxService inbox;

    public WhatsAppController(WhatsAppInboxService inbox) {
        this.inbox = inbox;
    }

    @GetMapping("/api/whatsapp/webhook")
    public ResponseEntity<String> verify(@RequestParam(name = "hub.mode", required = false) String mode,
                                         @RequestParam(name = "hub.verify_token", required = false) String token,
                                         @RequestParam(name = "hub.challenge", required = false) String challenge) {
        if ("subscribe".equals(mode) && token != null && token.equals(inbox.verifyToken()) && challenge != null) {
            return ResponseEntity.ok(challenge);
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    @PostMapping("/api/whatsapp/webhook")
    public ResponseEntity<Void> receive(@RequestBody String payload,
                                        @RequestHeader(value = "X-Hub-Signature-256", required = false) String signature) {
        if (!inbox.signatureValid(payload, signature)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        inbox.receive(payload);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/api/admin/whatsapp/setup")
    public WhatsAppInboxService.Setup setup() {
        return inbox.setup();
    }

    @GetMapping("/api/admin/whatsapp/conversations")
    public List<WhatsAppInboxService.Conversation> conversations() {
        return inbox.conversations();
    }

    @GetMapping("/api/admin/whatsapp/conversations/{waId}")
    public List<WhatsAppInboxService.Message> thread(@PathVariable String waId) {
        return inbox.thread(waId);
    }

    @GetMapping("/api/admin/whatsapp/messages/{id}/media")
    public ResponseEntity<byte[]> media(@PathVariable long id) {
        WhatsAppClient.Media media = inbox.media(id);
        if (media == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(media.contentType() == null ? "application/octet-stream" : media.contentType()))
                .cacheControl(CacheControl.noStore())
                .body(media.bytes());
    }

    @PostMapping("/api/admin/whatsapp/conversations/{waId}/reply")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reply(@PathVariable String waId, @Valid @RequestBody ReplyRequest body) {
        inbox.reply(waId, body.text());
    }
}
