package tn.ferraille.whatsapp;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ShortLinkController {

    private final SellerNotifier notifier;

    public ShortLinkController(SellerNotifier notifier) {
        this.notifier = notifier;
    }

    @GetMapping("/api/n/{code}")
    public ResponseEntity<Map<String, String>> resolve(@PathVariable String code) {
        String url = notifier.resolve(code);
        return url == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(Map.of("url", url));
    }
}
