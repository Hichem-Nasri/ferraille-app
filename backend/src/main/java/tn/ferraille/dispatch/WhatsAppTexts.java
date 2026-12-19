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
     * Message à l'acheteur venu par WhatsApp quand un vendeur a sa pièce.
     *
     * @param sellerName   le nom du vendeur
     * @param piece        la pièce demandée
     * @param price        le prix proposé, ou {@code null}
     * @param followUrl    l'adresse de la page « Ma demande » de l'acheteur
     * @return le texte à envoyer
     */
    static String buyerMatch(String sellerName, String piece, java.math.BigDecimal price, String followUrl) {
        return "✅ " + sellerName + " عندو القطعة اللي طلبتها (" + piece + ")"
                + (price != null ? " بـ " + price.stripTrailingZeros().toPlainString() + " DT" : "")
                + ".\nشوف شكون عندو وكلّمو من صفحة الطلب متاعك: " + followUrl + SIGNATURE;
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
