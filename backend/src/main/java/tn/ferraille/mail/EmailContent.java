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
     * Demande d'un client à mettre dans le récapitulatif d'un vendeur.
     *
     * @param label voiture et pièce cherchée
     * @param link  lien absolu vers la page de réponse
     */
    public record DigestItem(String label, String link) {
    }

    /**
     * Construit l'email récapitulatif des demandes de clients encore sans réponse pour un vendeur.
     *
     * @param firstName   prénom du vendeur, peut être vide
     * @param items       demandes à afficher, dans l'ordre
     * @param unsubscribe lien absolu de désinscription
     * @return l'email en HTML et en texte brut
     */
    public static Email digest(String firstName, java.util.List<DigestItem> items, String unsubscribe) {
        int count = items.size();
        String subject = count == 1
                ? "🔧 Un client cherche une pièce que tu as peut-être"
                : "🔧 " + count + " clients cherchent des pièces que tu as peut-être";
        String hello = firstName == null || firstName.isBlank() ? "Bonjour," : "Bonjour " + firstName.trim() + ",";
        String intro = (count == 1 ? "Ce client cherche une pièce" : "Ces clients cherchent une pièce")
                + " sur Ferraille et n'" + (count == 1 ? "a" : "ont") + " pas encore de réponse. Si tu l'as, clique dessus et dis "
                + "« Je l'ai » avec ton prix : le client te contacte directement sur WhatsApp.";
        StringBuilder rows = new StringBuilder();
        StringBuilder textRows = new StringBuilder();
        for (DigestItem item : items) {
            rows.append("""
                    <tr><td style="padding:10px 0;border-top:1px solid #ececea;font-size:15px">%s</td>
                    <td align="right" style="padding:10px 0;border-top:1px solid #ececea">
                    <a href="%s" style="display:inline-block;background:#1f6b3a;color:#ffffff;text-decoration:none;font-weight:bold;font-size:14px;padding:8px 14px;border-radius:6px;white-space:nowrap">Je l'ai</a>
                    </td></tr>
                    """.formatted(escape(oneLine(item.label())), escape(item.link())));
            textRows.append("• ").append(oneLine(item.label())).append(" → ").append(item.link()).append("\n");
        }
        String html = """
                <!DOCTYPE html>
                <html lang="fr"><body style="margin:0;padding:0;background:#f4f4f0;font-family:Arial,Helvetica,sans-serif;color:#1d1d1b">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f4f0;padding:24px 0">
                <tr><td align="center">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:520px;background:#ffffff;border-radius:12px;padding:28px">
                <tr><td colspan="2" style="font-size:20px;font-weight:bold;color:#1f6b3a;padding-bottom:16px">Ferraille</td></tr>
                <tr><td colspan="2" style="font-size:16px;padding-bottom:8px">%s</td></tr>
                <tr><td colspan="2" style="font-size:16px;line-height:1.5;padding-bottom:16px">%s</td></tr>
                %s
                <tr><td colspan="2" style="font-size:12px;color:#77776f;line-height:1.5;padding-top:24px">
                Tu reçois cet email parce que tu as un compte sur ferraille-tn.com.<br>
                <a href="%s" style="color:#77776f">Ne plus recevoir d'emails de Ferraille</a>
                </td></tr>
                </table>
                </td></tr></table>
                </body></html>
                """.formatted(escape(hello), escape(intro), rows, escape(unsubscribe));
        String text = hello + "\n\n" + intro + "\n\n" + textRows
                + "\nNe plus recevoir d'emails de Ferraille : " + unsubscribe + "\n";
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
