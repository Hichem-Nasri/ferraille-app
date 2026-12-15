package tn.ferraille.mail;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lien de désinscription présent en bas de chaque email.
 */
@RestController
@RequiredArgsConstructor
public class EmailController {

    private final EmailService emailService;

    /**
     * Envoie à chaque vendeur avec email le récapitulatif des demandes de clients encore sans réponse.
     *
     * @param days ancienneté maximale des demandes, en jours
     * @return le nombre de vendeurs prévenus et de demandes concernées
     */
    @org.springframework.web.bind.annotation.PostMapping("/api/admin/emails/rattrapage")
    public EmailService.DigestResult sendDigests(@RequestParam(value = "jours", defaultValue = "7") int days) {
        if (!emailService.enabled()) {
            throw tn.ferraille.common.ApiException.badRequest("Les emails ne sont pas configurés.");
        }
        return emailService.sendRequestDigests(days);
    }

    /**
     * Désinscrit l'utilisateur des emails de notification.
     *
     * @param userId    identifiant de l'utilisateur
     * @param signature signature du lien
     * @return une page de confirmation
     */
    @GetMapping(value = "/api/email/desabonnement", produces = MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
    public ResponseEntity<String> unsubscribe(@RequestParam("u") Long userId, @RequestParam("s") String signature) {
        boolean done = emailService.unsubscribe(userId, signature);
        String message = done
                ? "C'est noté : tu ne recevras plus d'emails de Ferraille."
                : "Ce lien n'est pas valide.";
        String html = """
                <!DOCTYPE html><html lang="fr"><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1"><title>Ferraille</title></head>
                <body style="font-family:Arial,Helvetica,sans-serif;text-align:center;padding:48px 16px;color:#1d1d1b">
                <p style="font-size:20px;font-weight:bold;color:#1f6b3a">Ferraille</p>
                <p style="font-size:16px">%s</p>
                <p><a href="/" style="color:#1f6b3a">Retour au site</a></p>
                </body></html>""".formatted(message);
        return ResponseEntity.status(done ? 200 : 400).body(html);
    }
}
