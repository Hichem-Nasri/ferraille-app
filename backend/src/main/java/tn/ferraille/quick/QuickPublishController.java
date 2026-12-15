package tn.ferraille.quick;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tn.ferraille.ai.AiService;
import tn.ferraille.ai.AiService.Identification;
import tn.ferraille.common.ApiException;
import tn.ferraille.listing.ListingDtos.ListingDetail;
import tn.ferraille.listing.ListingDtos.ListingRequest;
import tn.ferraille.listing.ListingService;
import tn.ferraille.security.AuthenticatedUser;
import tn.ferraille.upload.UploadController;
import tn.ferraille.upload.UploadController.UploadResponse;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class QuickPublishController {

    private static final int DAILY_LIMIT = 40;
    private static final SecureRandom RANDOM = new SecureRandom();

    public record QuickSeller(String sellerName, String city, String makes, boolean aiEnabled, long activeListings) {
    }

    public record PublishLink(String url, String token) {
    }

    public record GuestStart(@NotBlank @Size(max = 60) String name,
                             @NotBlank @Pattern(regexp = "^[+0-9 ]{8,20}$", message = "Numéro WhatsApp invalide") String whatsapp,
                             @Size(max = 80) String city,
                             @Size(max = 120) String shopName,
                             @Size(max = 60) String source,
                             @jakarta.validation.constraints.Email(message = "E-mail invalide") @Size(max = 160) String email) {
    }

    private final JdbcTemplate jdbc;
    private final ListingService listingService;
    private final UploadController uploadController;
    private final AiService aiService;

    @Value("${ferraille.public-url:}")
    private String publicUrl;

    @GetMapping("/api/quick/{token}")
    public QuickSeller seller(@PathVariable String token) {
        Long sellerId = sellerId(token);
        Map<String, Object> u = jdbc.queryForMap("""
                select coalesce(nullif(shop_name, ''), full_name) as name, city, makes,
                       (select count(*) from listings l where l.seller_id = users.id and l.status = 'ACTIVE') as active
                from users where id = ?""", sellerId);
        return new QuickSeller((String) u.get("name"), (String) u.get("city"), (String) u.get("makes"),
                aiService.enabled(), ((Number) u.get("active")).longValue());
    }

    @PostMapping("/api/quick/{token}/uploads")
    @ResponseStatus(HttpStatus.CREATED)
    public UploadResponse upload(@PathVariable String token, @RequestParam("files") List<MultipartFile> files) throws IOException {
        sellerId(token);
        return uploadController.upload(files);
    }

    @PostMapping("/api/quick/{token}/listings")
    @ResponseStatus(HttpStatus.CREATED)
    public ListingDetail publish(@PathVariable String token, @Valid @RequestBody ListingRequest body) {
        Long sellerId = sellerId(token);
        Integer today = jdbc.queryForObject(
                "select count(*) from listings where seller_id = ? and created_at > now() - interval '1 day'",
                Integer.class, sellerId);
        if (today != null && today >= DAILY_LIMIT) {
            throw ApiException.badRequest("Limite de " + DAILY_LIMIT + " annonces par jour atteinte.");
        }
        return listingService.create(sellerId, body);
    }

    @org.springframework.web.bind.annotation.PutMapping("/api/quick/{token}/listings/{id:\\d+}/photos")
    public ListingDetail updatePhotos(@PathVariable String token, @PathVariable Long id,
                                      @Valid @RequestBody tn.ferraille.listing.ListingController.PhotosRequest body) {
        return listingService.updatePhotos(sellerId(token), false, id, body.photos());
    }

    @PostMapping("/api/quick/{token}/identify")
    public Identification identifyForSeller(@PathVariable String token, @RequestParam("file") MultipartFile file) throws IOException {
        sellerId(token);
        return aiService.identify(file, "t:" + token);
    }

    @PostMapping("/api/identify")
    public Identification identify(@RequestParam("file") MultipartFile file, HttpServletRequest request) throws IOException {
        String forwarded = request.getHeader("X-Forwarded-For");
        String ip = forwarded != null && !forwarded.isBlank() ? forwarded.split(",")[0].trim() : request.getRemoteAddr();
        return aiService.identify(file, "ip:" + ip);
    }

    /**
     * Crée un compte vendeur sans e-mail ni mot de passe, identifié par son WhatsApp,
     * et renvoie son lien personnel de publication.
     */
    @PostMapping("/api/quick/start")
    @ResponseStatus(HttpStatus.CREATED)
    public PublishLink startAsGuest(@Valid @RequestBody GuestStart body) {
        String digits = body.whatsapp().replaceAll("\\D", "");
        if (digits.length() < 8) {
            throw ApiException.badRequest("Numéro WhatsApp invalide");
        }
        Long recent = jdbc.queryForObject(
                "select count(*) from users where email is null and password_hash is null and facebook_id is null"
                        + " and created_at >= now() - interval '1 hour'", Long.class);
        if (recent != null && recent >= 30) {
            throw ApiException.badRequest("Trop d'inscriptions en ce moment, réessaie dans un moment.");
        }
        Long sameNumber = jdbc.queryForObject(
                "select count(*) from users where regexp_replace(coalesce(whatsapp, ''), '\\D', '', 'g') = ?"
                        + " and created_at >= now() - interval '1 day'", Long.class, digits);
        if (sameNumber != null && sameNumber >= 3) {
            throw ApiException.badRequest("Ce numéro a déjà été utilisé aujourd'hui. Utilise le lien reçu la première fois.");
        }
        boolean pro = body.shopName() != null && !body.shopName().isBlank();
        String city = body.city() == null || body.city().isBlank() ? null : body.city().trim();
        String source = body.source() == null ? null : body.source().replaceAll("[^A-Za-z0-9_-]", "");
        String email = body.email() == null || body.email().isBlank() ? null : body.email().trim().toLowerCase(java.util.Locale.ROOT);
        Long id = jdbc.queryForObject(
                "insert into users (full_name, whatsapp, city, seller_type, shop_name, role, signup_source, notify_email)"
                        + " values (?, ?, ?, ?, ?, 'USER', ?, ?) returning id",
                Long.class, body.name().trim(), body.whatsapp().trim(), city, pro ? "PRO" : "PARTICULIER",
                pro ? body.shopName().trim() : null, source == null || source.isBlank() ? null : source, email);
        return link(id);
    }

    @GetMapping("/api/me/publish-link")
    public PublishLink myLink(@AuthenticationPrincipal AuthenticatedUser user) {
        return link(user.id());
    }

    @PostMapping("/api/admin/users/{id:\\d+}/publish-link")
    public PublishLink adminLink(@PathVariable Long id) {
        return link(id);
    }

    private PublishLink link(Long userId) {
        String token = jdbc.queryForObject("select publish_token from users where id = ?", String.class, userId);
        if (token == null) {
            byte[] bytes = new byte[18];
            RANDOM.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            jdbc.update("update users set publish_token = ? where id = ? and publish_token is null", token, userId);
            token = jdbc.queryForObject("select publish_token from users where id = ?", String.class, userId);
        }
        String base = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
        return new PublishLink(base + "/publier/" + token, token);
    }

    private Long sellerId(String token) {
        if (token == null || token.length() < 16 || token.length() > 40) {
            throw ApiException.notFound("Lien de publication invalide");
        }
        try {
            return jdbc.queryForObject(
                    "select id from users where publish_token = ? and full_name <> 'Compte supprimé'", Long.class, token);
        } catch (EmptyResultDataAccessException e) {
            throw ApiException.notFound("Lien de publication invalide");
        }
    }
}
