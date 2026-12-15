package tn.ferraille.mail;

/**
 * Construit le contenu d'un email de notification Ferraille, en HTML et en texte brut.
 */
public final class EmailContent {

    /**
     * Email prêt à être envoyé.
     *
     * @param subject objet de l'email
     * @param html    version HTML
     * @param text    version texte brut
     */
    public record Email(String subject, String html, String text) {
    }

    private EmailContent() {
    }

    /**
     * Construit un email de notification avec un bouton vers la page concernée.
     *
     * @param firstName   prénom du destinataire, peut être vide
     * @param title       titre de la notification, utilisé comme objet
     * @param body        texte de la notification
     * @param link        lien absolu vers la page concernée
     * @param unsubscribe lien absolu de désinscription
     * @return l'email en HTML et en texte brut
     */
    public static Email build(String firstName, String title, String body, String link, String unsubscribe) {
        String subject = oneLine(title);
        String hello = firstName == null || firstName.isBlank() ? "Bonjour," : "Bonjour " + firstName.trim() + ",";
        String cleanBody = oneLine(body);
        String html = """
                <!DOCTYPE html>
                <html lang="fr"><body style="margin:0;padding:0;background:#f4f4f0;font-family:Arial,Helvetica,sans-serif;color:#1d1d1b">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f4f0;padding:24px 0">
                <tr><td align="center">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:520px;background:#ffffff;border-radius:12px;padding:28px">
                <tr><td style="font-size:20px;font-weight:bold;color:#1f6b3a;padding-bottom:16px">Ferraille</td></tr>
                <tr><td style="font-size:16px;padding-bottom:8px">%s</td></tr>
                <tr><td style="font-size:18px;font-weight:bold;padding-bottom:8px">%s</td></tr>
                <tr><td style="font-size:16px;line-height:1.5;padding-bottom:24px">%s</td></tr>
                <tr><td align="center" style="padding-bottom:24px">
                <a href="%s" style="display:inline-block;background:#1f6b3a;color:#ffffff;text-decoration:none;font-weight:bold;font-size:16px;padding:14px 28px;border-radius:8px">Ouvrir sur Ferraille</a>
                </td></tr>
                <tr><td style="font-size:12px;color:#77776f;line-height:1.5">
                Tu reçois cet email parce que tu as un compte sur ferraille-tn.com.<br>
                <a href="%s" style="color:#77776f">Ne plus recevoir d'emails de Ferraille</a>
                </td></tr>
                </table>
                </td></tr></table>
                </body></html>
                """.formatted(escape(hello), escape(subject), escape(cleanBody), escape(link), escape(unsubscribe));
        String text = hello + "\n\n" + subject + "\n" + cleanBody + "\n\nOuvrir sur Ferraille : " + link
                + "\n\nNe plus recevoir d'emails de Ferraille : " + unsubscribe + "\n";
        return new Email(subject, html, text);
    }

    /**
     * Échappe les caractères spéciaux HTML.
     *
     * @param value texte brut
     * @return texte sûr à insérer dans du HTML
     */
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String oneLine(String value) {
        return value == null ? "" : value.replaceAll("\\s+", " ").trim();
    }
}
