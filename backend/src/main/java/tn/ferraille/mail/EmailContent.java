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

    /**
     * Étape affichée dans un email d'accueil : un titre, une explication et un bouton facultatif.
     *
     * @param title  titre de l'étape
     * @param text   explication
     * @param label  texte du bouton, ou {@code null} sans bouton
     * @param link   lien absolu du bouton, ou {@code null}
     */
    public record Step(String title, String text, String label, String link) {
    }

    /**
     * Construit l'email de bienvenue envoyé juste après l'inscription.
     *
     * @param firstName   prénom du membre, peut être vide
     * @param publish     lien absolu vers la page de publication
     * @param profile     lien absolu vers le profil
     * @param requests    lien absolu vers les demandes de pièces
     * @param unsubscribe lien absolu de désinscription
     * @return l'email en HTML et en texte brut
     */
    public static Email welcome(String firstName, String publish, String profile, String requests, String unsubscribe) {
        String intro = "Ton compte Ferraille est prêt. Ferraille met en relation les vendeurs de pièces auto d'occasion avec les acheteurs de toute la Tunisie : "
                + "ils te contactent directement sur WhatsApp ou par téléphone, gratuitement et sans commission.";
        java.util.List<Step> steps = java.util.List.of(
                new Step("1. Publie ta première pièce", "Une photo, la voiture et le prix : une minute suffit. Chaque pièce publiée est vue par les acheteurs et sur Google.",
                        "Publier une pièce", publish),
                new Step("2. Vérifie ton numéro WhatsApp", "C'est sur ce numéro que les acheteurs t'écrivent. Vérifie-le dans ton profil.",
                        "Mon profil", profile),
                new Step("3. Partage tes annonces", "Après la publication, Ferraille crée une image prête à partager sur Facebook ou WhatsApp.", null, null),
                new Step("Tu cherches une pièce ?", "Fais une demande : elle part aux vendeurs de ta marque, et celui qui l'a te contacte.",
                        "Demander une pièce", requests));
        return steps("Bienvenue sur Ferraille 👋", firstName, intro, steps,
                "مرحبا بيك في Ferraille ! انشر قطعك بلاش والحرفاء يكلموك مباشرة على الواتساب.", unsubscribe);
    }

    /**
     * Construit le rappel envoyé aux inscrits qui n'ont encore publié aucune pièce.
     *
     * @param firstName   prénom du membre, peut être vide
     * @param contacts    contacts d'acheteurs vers des vendeurs sur les 7 derniers jours
     * @param requests    demandes de pièces sur les 7 derniers jours
     * @param publish     lien absolu vers la page de publication
     * @param unsubscribe lien absolu de désinscription
     * @return l'email en HTML et en texte brut
     */
    public static Email firstListingReminder(String firstName, int contacts, int requests, String publish, String unsubscribe) {
        String intro = "Tu es inscrit sur Ferraille mais tu n'as pas encore publié de pièce. Cette semaine, les acheteurs ont contacté des vendeurs "
                + contacts + " fois et ont fait " + requests + " demandes de pièces. Ils cherchent peut-être la tienne.";
        java.util.List<Step> steps = java.util.List.of(
                new Step("Publie en une minute", "Prends une photo de la pièce, choisis la voiture et indique ton prix. C'est gratuit et sans commission.",
                        "Publier ma première pièce", publish),
                new Step("Mets un prix", "Les annonces avec un prix reçoivent plus d'appels que celles « à discuter ».", null, null));
        return steps("Ta première pièce sur Ferraille ? Une minute suffit", firstName, intro, steps,
                "عندك قطعة تحب تبيعها ؟ انشرها بلاش في دقيقة، والحرفاء يكلموك مباشرة.", unsubscribe);
    }

    private static Email steps(String subject, String firstName, String intro, java.util.List<Step> steps, String arabic, String unsubscribe) {
        String hello = firstName == null || firstName.isBlank() ? "Bonjour," : "Bonjour " + firstName.trim() + ",";
        StringBuilder rows = new StringBuilder();
        StringBuilder text = new StringBuilder(hello).append("\n\n").append(intro).append("\n\n");
        for (Step step : steps) {
            rows.append("""
                    <tr><td style="padding:14px 16px;background:#f4f8f1;border-radius:10px">
                    <div style="font-size:16px;font-weight:bold;color:#1f6b3a;padding-bottom:4px">%s</div>
                    <div style="font-size:15px;line-height:1.5">%s</div>
                    """.formatted(escape(step.title()), escape(step.text())));
            text.append(step.title()).append("\n").append(step.text()).append("\n");
            if (step.label() != null && step.link() != null) {
                rows.append("""
                        <div style="padding-top:12px"><a href="%s" style="display:inline-block;background:#1f6b3a;color:#ffffff;text-decoration:none;font-weight:bold;font-size:15px;padding:11px 22px;border-radius:8px">%s</a></div>
                        """.formatted(escape(step.link()), escape(step.label())));
                text.append(step.label()).append(" : ").append(step.link()).append("\n");
            }
            rows.append("</td></tr><tr><td style=\"height:10px\"></td></tr>");
            text.append("\n");
        }
        String html = """
                <!DOCTYPE html>
                <html lang="fr"><body style="margin:0;padding:0;background:#f4f4f0;font-family:Arial,Helvetica,sans-serif;color:#1d1d1b">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f4f0;padding:24px 0">
                <tr><td align="center">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:520px;background:#ffffff;border-radius:12px;padding:28px">
                <tr><td style="font-size:20px;font-weight:bold;color:#1f6b3a;padding-bottom:16px">Ferraille</td></tr>
                <tr><td style="font-size:16px;padding-bottom:8px">%s</td></tr>
                <tr><td style="font-size:16px;line-height:1.5;padding-bottom:18px">%s</td></tr>
                %s
                <tr><td dir="rtl" style="font-size:16px;line-height:1.6;padding:8px 0 20px;text-align:right">%s</td></tr>
                <tr><td style="font-size:12px;color:#77776f;line-height:1.5">
                Tu reçois cet email parce que tu as un compte sur ferraille-tn.com.<br>
                <a href="%s" style="color:#77776f">Ne plus recevoir d'emails de Ferraille</a>
                </td></tr>
                </table>
                </td></tr></table>
                </body></html>
                """.formatted(escape(hello), escape(intro), rows, escape(arabic), escape(unsubscribe));
        text.append(arabic).append("\n\nNe plus recevoir d'emails de Ferraille : ").append(unsubscribe).append("\n");
        return new Email(subject, html, text.toString());
    }

    /**
     * Construit l'email qui envoie à un vendeur l'affiche avec le QR code de sa page. L'affiche est jointe à l'email
     * et affichée dans le corps sous l'identifiant {@code cid:affiche}.
     *
     * @param firstName   prénom du vendeur, peut être vide
     * @param page        lien absolu vers la page du vendeur
     * @param unsubscribe lien absolu de désinscription
     * @return l'email en HTML et en texte brut
     */
    public static Email qrPoster(String firstName, String page, String unsubscribe) {
        String subject = "أفيش الـ QR متاعك على Ferraille";
        String hello = firstName == null || firstName.isBlank() ? "عسلامة،" : "عسلامة " + firstName.trim() + "،";
        String l1 = "حضّرنالك أفيش فيها QR code يهزّ ديراكت لصفحتك على Ferraille.";
        String l2 = "طبعها وعلّقها في الكاسّة، ولا ابعثها لكليونتك في WhatsApp: الشاري يسكاني، يشوف قطايعك ويكلّمك ديراكت.";
        String l3 = "بلاش وبلا عمولة.";
        String sign = "فريق Ferraille";
        String html = """
                <!DOCTYPE html>
                <html lang="ar" dir="rtl"><body style="margin:0;padding:0;background:#f4f4f0;font-family:Arial,Helvetica,sans-serif;color:#1d1d1b">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f4f0;padding:24px 0">
                <tr><td align="center">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" dir="rtl" style="max-width:520px;background:#ffffff;border-radius:12px;padding:28px;text-align:right">
                <tr><td style="font-size:20px;font-weight:bold;color:#1f6b3a;padding-bottom:16px;text-align:left" dir="ltr">Ferraille</td></tr>
                <tr><td style="font-size:17px;padding-bottom:10px">%s</td></tr>
                <tr><td style="font-size:17px;line-height:1.7;padding-bottom:6px">%s</td></tr>
                <tr><td style="font-size:17px;line-height:1.7;padding-bottom:6px">%s</td></tr>
                <tr><td style="font-size:17px;line-height:1.7;font-weight:bold;padding-bottom:18px">%s</td></tr>
                <tr><td align="center" style="padding-bottom:18px"><img src="cid:affiche" alt="Affiche QR Ferraille" width="420" style="width:100%%;max-width:420px;height:auto;border-radius:8px;display:block"></td></tr>
                <tr><td align="center" style="padding-bottom:22px">
                <a href="%s" style="display:inline-block;background:#1f6b3a;color:#ffffff;text-decoration:none;font-weight:bold;font-size:16px;padding:14px 28px;border-radius:8px">شوف صفحتك</a>
                </td></tr>
                <tr><td style="font-size:16px;padding-bottom:20px">%s</td></tr>
                <tr><td style="font-size:12px;color:#77776f;line-height:1.5;text-align:left" dir="ltr">
                L'affiche est aussi en pièce jointe, prête à imprimer en A4.<br>
                Tu reçois cet email parce que tu as un compte sur ferraille-tn.com.<br>
                <a href="%s" style="color:#77776f">Ne plus recevoir d'emails de Ferraille</a>
                </td></tr>
                </table>
                </td></tr></table>
                </body></html>
                """.formatted(escape(hello), escape(l1), escape(l2), escape(l3), escape(page), escape(sign), escape(unsubscribe));
        String text = hello + "\n\n" + l1 + "\n" + l2 + "\n" + l3 + "\n\nشوف صفحتك : " + page + "\n\n" + sign
                + "\n\nL'affiche est en pièce jointe, prête à imprimer en A4.\nNe plus recevoir d'emails de Ferraille : " + unsubscribe + "\n";
        return new Email(subject, html, text);
    }

    /**
     * Construit l'email qui remercie un vendeur et lui annonce que ses annonces sont mises en avant.
     *
     * @param firstName   prénom, peut être vide
     * @param days        durée du boost en jours
     * @param page        lien vers ses annonces
     * @param unsubscribe lien de désabonnement
     * @return l'email en HTML et en texte brut
     */
    public static Email boostThanks(String firstName, int days, String page, String unsubscribe) {
        String subject = "شكرا ! القطايع متاعك ولاو مميّزين على Ferraille ⭐";
        String hello = firstName == null || firstName.isBlank() ? "عسلامة،" : "عسلامة " + firstName.trim() + "،";
        String l1 = "شكرا على الثقة متاعك في Ferraille 🙏 إنت من البيّاعة اللي يجاوبو على طلبات الحرفاء.";
        String l2 = "باش نشكروك، القطايع متاعك ولاو في الأول في السيت مع علامة «⭐ مميّز» لمدة " + days + " يوم، بلاش.";
        String l3 = "كمّل انشر قطايعك، حتى الجدد يولّيو مميّزين تلقائيا.";
        String sign = "فريق Ferraille";
        String html = """
                <!DOCTYPE html>
                <html lang="ar" dir="rtl"><body style="margin:0;padding:0;background:#f4f4f0;font-family:Arial,Helvetica,sans-serif;color:#1d1d1b">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f4f0;padding:24px 0">
                <tr><td align="center">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" dir="rtl" style="max-width:520px;background:#ffffff;border-radius:12px;padding:28px;text-align:right">
                <tr><td style="font-size:20px;font-weight:bold;color:#1f6b3a;padding-bottom:16px;text-align:left" dir="ltr">Ferraille</td></tr>
                <tr><td style="font-size:17px;padding-bottom:10px">%s</td></tr>
                <tr><td style="font-size:17px;line-height:1.7;padding-bottom:6px">%s</td></tr>
                <tr><td style="font-size:17px;line-height:1.7;font-weight:bold;padding-bottom:6px">%s</td></tr>
                <tr><td style="font-size:17px;line-height:1.7;padding-bottom:18px">%s</td></tr>
                <tr><td align="center" style="padding-bottom:22px">
                <a href="%s" style="display:inline-block;background:#1f6b3a;color:#ffffff;text-decoration:none;font-weight:bold;font-size:16px;padding:14px 28px;border-radius:8px">شوف قطايعك</a>
                </td></tr>
                <tr><td style="font-size:16px;padding-bottom:20px">%s</td></tr>
                <tr><td style="font-size:12px;color:#77776f;line-height:1.5;text-align:left" dir="ltr">
                Tu reçois cet email parce que tu as un compte sur ferraille-tn.com.<br>
                <a href="%s" style="color:#77776f">Ne plus recevoir d'emails de Ferraille</a>
                </td></tr>
                </table>
                </td></tr></table>
                </body></html>
                """.formatted(escape(hello), escape(l1), escape(l2), escape(l3), escape(page), escape(sign), escape(unsubscribe));
        String text = hello + "\n\n" + l1 + "\n" + l2 + "\n" + l3 + "\n\nشوف قطايعك : " + page + "\n\n" + sign
                + "\n\nNe plus recevoir d'emails de Ferraille : " + unsubscribe + "\n";
        return new Email(subject, html, text);
    }

    /**
     * Construit l'email avec le lien pour choisir un nouveau mot de passe.
     *
     * @param firstName prénom, peut être vide
     * @param link      lien absolu de réinitialisation, valable une heure
     * @return l'email en HTML et en texte brut
     */
    public static Email passwordReset(String firstName, String link) {
        String subject = "Ton nouveau mot de passe Ferraille";
        String hello = firstName == null || firstName.isBlank() ? "Bonjour," : "Bonjour " + firstName.trim() + ",";
        String l1 = "Tu as demandé à changer ton mot de passe sur Ferraille. Clique sur le bouton pour en choisir un nouveau.";
        String l2 = "Le lien marche pendant 1 heure et une seule fois.";
        String l3 = "Si ce n'est pas toi, ignore cet email : ton mot de passe ne change pas.";
        String ar = "نسيت كلمة السر ؟ اضغط على الزر واختار كلمة سر جديدة.";
        String html = """
                <!DOCTYPE html>
                <html lang="fr"><body style="margin:0;padding:0;background:#f4f4f0;font-family:Arial,Helvetica,sans-serif;color:#1d1d1b">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f4f0;padding:24px 0">
                <tr><td align="center">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:520px;background:#ffffff;border-radius:12px;padding:28px">
                <tr><td style="font-size:20px;font-weight:bold;color:#1f6b3a;padding-bottom:16px">Ferraille</td></tr>
                <tr><td style="font-size:16px;padding-bottom:10px">%s</td></tr>
                <tr><td style="font-size:16px;line-height:1.6;padding-bottom:8px">%s</td></tr>
                <tr><td style="font-size:16px;line-height:1.7;padding-bottom:20px;text-align:right" dir="rtl">%s</td></tr>
                <tr><td align="center" style="padding-bottom:20px">
                <a href="%s" style="display:inline-block;background:#1f6b3a;color:#ffffff;text-decoration:none;font-weight:bold;font-size:16px;padding:14px 28px;border-radius:8px">Choisir un nouveau mot de passe</a>
                </td></tr>
                <tr><td style="font-size:14px;color:#55554f;line-height:1.6;padding-bottom:6px">%s</td></tr>
                <tr><td style="font-size:14px;color:#55554f;line-height:1.6;padding-bottom:18px">%s</td></tr>
                <tr><td style="font-size:15px">L'équipe Ferraille</td></tr>
                </table>
                </td></tr></table>
                </body></html>
                """.formatted(escape(hello), escape(l1), escape(ar), escape(link), escape(l2), escape(l3));
        String text = hello + "\n\n" + l1 + "\n" + ar + "\n\n" + link + "\n\n" + l2 + "\n" + l3 + "\n\nL'équipe Ferraille\n";
        return new Email(subject, html, text);
    }

    private static String oneLine(String value) {
        return value == null ? "" : value.replaceAll("\\s+", " ").trim();
    }
}
