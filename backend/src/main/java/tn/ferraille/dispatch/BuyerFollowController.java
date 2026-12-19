package tn.ferraille.dispatch;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BuyerFollowController {

    private final BuyerFollow follow;

    public BuyerFollowController(BuyerFollow follow) {
        this.follow = follow;
    }

    @GetMapping("/api/ma-demande/{token}")
    public ResponseEntity<BuyerFollow.MyRequest> find(@PathVariable String token) {
        BuyerFollow.MyRequest request = follow.find(token);
        return request == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(request);
    }

    @PostMapping("/api/ma-demande/{token}/contact/{sellerId}")
    public ResponseEntity<Void> contacted(@PathVariable String token, @PathVariable Long sellerId,
                                          @RequestParam(defaultValue = "whatsapp") String channel) {
        follow.contacted(token, sellerId, channel);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/ma-demande/{token}/fermer")
    public ResponseEntity<Map<String, Boolean>> close(@PathVariable String token) {
        return ResponseEntity.ok(Map.of("closed", follow.close(token)));
    }
}
