package tn.ferraille.settings;

import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Réglages publics du site, modifiables depuis l'administration sans redéploiement.
 */
@RestController
@Validated
@RequiredArgsConstructor
public class PublicSettingsController {

    private static final String META_PIXEL = "meta.pixel";
    private static final String GA4 = "ga4.id";

    private final JdbcTemplate jdbc;

    /**
     * Réglages lus par le site au démarrage.
     *
     * @param metaPixelId identifiant du pixel Meta, absent s'il n'est pas configuré
     * @param ga4Id       identifiant de mesure Google Analytics 4, absent s'il n'est pas configuré
     */
    public record PublicSettings(String metaPixelId, String ga4Id) {
    }

    /**
     * Nouvel identifiant de mesure Google Analytics 4 ; une valeur vide le désactive.
     *
     * @param ga4Id identifiant de la forme G-XXXXXXX
     */
    public record Ga4Update(@Pattern(regexp = "^$|^G-[A-Z0-9]{6,14}$") String ga4Id) {
    }

    /**
     * Nouvel identifiant de pixel Meta ; une valeur vide le désactive.
     *
     * @param metaPixelId identifiant numérique du pixel
     */
    public record MetaPixelUpdate(@Pattern(regexp = "^$|^[0-9]{10,20}$") String metaPixelId) {
    }

    /**
     * Renvoie les réglages publics.
     *
     * @return réglages publics
     */
    @GetMapping("/api/settings")
    public PublicSettings settings() {
        return new PublicSettings(value(META_PIXEL), value(GA4));
    }

    /**
     * Enregistre ou retire l'identifiant du pixel Meta.
     *
     * @param body nouvel identifiant
     */
    @PutMapping("/api/admin/settings/meta-pixel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateMetaPixel(@jakarta.validation.Valid @RequestBody MetaPixelUpdate body) {
        String id = body.metaPixelId() == null ? "" : body.metaPixelId().trim();
        if (id.isEmpty()) {
            jdbc.update("delete from app_settings where key = ?", META_PIXEL);
            return;
        }
        jdbc.update("insert into app_settings (key, value) values (?, ?) on conflict (key) do update set value = excluded.value",
                META_PIXEL, id);
    }

    /**
     * Enregistre ou retire l'identifiant de mesure Google Analytics 4.
     *
     * @param body nouvel identifiant
     */
    @PutMapping("/api/admin/settings/ga4")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateGa4(@jakarta.validation.Valid @RequestBody Ga4Update body) {
        String id = body.ga4Id() == null ? "" : body.ga4Id().trim().toUpperCase(java.util.Locale.ROOT);
        if (id.isEmpty()) {
            jdbc.update("delete from app_settings where key = ?", GA4);
            return;
        }
        jdbc.update("insert into app_settings (key, value) values (?, ?) on conflict (key) do update set value = excluded.value", GA4, id);
    }

    private String value(String key) {
        List<String> found = jdbc.queryForList("select value from app_settings where key = ?", String.class, key);
        return found.isEmpty() ? null : found.get(0);
    }
}
