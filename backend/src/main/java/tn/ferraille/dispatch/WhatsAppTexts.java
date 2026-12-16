package tn.ferraille.dispatch;

/**
 * Messages renvoyés au vendeur après sa réponse par bouton WhatsApp.
 */
final class WhatsAppTexts {

    private static final String SIGNATURE = "\nفريق Ferraille";

    private WhatsAppTexts() {
    }

    /**
     * Remerciement quand le vendeur a la pièce, avec le moyen de joindre le client.
     *
     * @param buyerName   le nom du client, éventuellement absent
     * @param buyerNumber le numéro WhatsApp du client au format international, ou {@code null}
     * @param link        le lien de la demande
     * @return le texte à envoyer
     */
    static String thanksYes(String buyerName, String buyerNumber, String link) {
        String first = buyerName == null || buyerName.isBlank() ? "" : " " + buyerName.trim().split("\\s+")[0];
        StringBuilder text = new StringBuilder("يعطيك الصحة 🙏\n");
        if (buyerNumber != null) {
            text.append("الحريف").append(first).append(" يستنى فيك، كلّمو توّا على الواتساب:\n")
                    .append("https://wa.me/").append(buyerNumber).append('\n');
        } else {
            text.append("بعثنا للحريف").append(first).append(" الرقم متاعك باش يكلّمك.\n");
        }
        return text.append("تفاصيل الطلب: ").append(link).append(SIGNATURE).toString();
    }

    /**
     * Remerciement quand le vendeur n'a pas la pièce.
     *
     * @return le texte à envoyer
     */
    static String thanksNo() {
        return "مرسي على الجواب 🙏 كي يجي طلب جديد نبعثولك." + SIGNATURE;
    }

    /**
     * Réponse quand la demande est déjà fermée.
     *
     * @return le texte à envoyer
     */
    static String closed() {
        return "مرسي 🙏 الطلب هذا تسكّر. نبعثولك الطلبات الجاية." + SIGNATURE;
    }
}
