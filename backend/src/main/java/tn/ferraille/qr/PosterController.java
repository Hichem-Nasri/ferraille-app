package tn.ferraille.qr;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import tn.ferraille.common.ApiException;
import tn.ferraille.mail.EmailService;
import tn.ferraille.user.User;
import tn.ferraille.user.UserRepository;

import java.time.Duration;

/**
 * Affiche à imprimer d'une casse, avec le QR code de sa page.
 */
@RestController
@RequiredArgsConstructor
public class PosterController {

    private final UserRepository users;
    private final EmailService emailService;

    /**
     * @param id identifiant du vendeur
     * @return l'affiche A4 en PNG
     */
    @GetMapping(value = "/api/sellers/{id}/affiche.png", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> poster(@PathVariable Long id) {
        User u = users.findById(id).filter(x -> !"ADMIN".equals(String.valueOf(x.getRole())))
                .orElseThrow(() -> ApiException.notFound("Vendeur introuvable"));
        byte[] png = PosterRenderer.png(QrMatrix.encode(emailService.qrLink(id)), u.getDisplayName(), u.getCity());
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofHours(6)).cachePublic()).body(png);
    }
}
