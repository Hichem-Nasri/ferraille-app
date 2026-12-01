package tn.ferraille.favorite;

import java.util.Map;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/listings")
public class FavoriteController {

    public record FavoriteRequest(String key) {
    }

    private final FavoriteService service;

    public FavoriteController(FavoriteService service) {
        this.service = service;
    }

    @PostMapping("/{id:\\d+}/favorite")
    public Map<String, Integer> add(@PathVariable Long id, @RequestBody FavoriteRequest body) {
        return Map.of("favorites", service.add(id, body.key()));
    }

    @PostMapping("/{id:\\d+}/unfavorite")
    public Map<String, Integer> remove(@PathVariable Long id, @RequestBody FavoriteRequest body) {
        return Map.of("favorites", service.remove(id, body.key()));
    }
}
