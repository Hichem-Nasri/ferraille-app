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

    /**
     * Vendeur à présenter à l'acheteur.
     *
     * @param name   le nom du vendeur
     * @param city   sa ville, éventuellement absente
     * @param price  le prix proposé, ou {@code null}
     * @param number son numéro WhatsApp au format international
     */
    record Seller(String name, String city, java.math.BigDecimal price, String number) {
    }

    /**
     * Réponse à l'acheteur qui écrit après le message « pièce trouvée » : les vendeurs qui ont sa pièce et leur lien WhatsApp.
     *
     * @param piece   la pièce demandée
     * @param sellers les vendeurs qui ont répondu « je l'ai »
     * @return le texte à envoyer
     */
    static String sellersFound(String piece, java.util.List<Seller> sellers) {
        StringBuilder text = new StringBuilder("👋 هاو شكون عندو القطعة (").append(piece).append("):\n");
        for (Seller seller : sellers) {
            text.append("\n• ").append(seller.name());
            if (seller.city() != null && !seller.city().isBlank()) {
                text.append(" في ").append(seller.city().trim());
            }
            if (seller.price() != null) {
                text.append(" · ").append(seller.price().stripTrailingZeros().toPlainString()).append(" DT");
            }
            text.append("\nhttps://wa.me/").append(seller.number()).append('\n');
        }
        return text.append("\nكلّمو مباشرة على الواتساب 📲").append(SIGNATURE).toString();
    }

    /**
     * Réponse à l'acheteur qui a acheté chez un vendeur Ferraille, avec le lien pour donner son avis.
     *
     * @param followUrl l'adresse de la page « Ma demande »
     * @return le texte à envoyer
     */
    static String boughtHere(String followUrl) {
        return "مبروك 🎉 يعطيك الصحة على الثقة.\nعاوننا وأعطي رأيك في البيّاع (دقيقة وحدة): " + followUrl + SIGNATURE;
    }

    /**
     * Réponse à l'acheteur qui a trouvé sa pièce ailleurs.
     *
     * @param requestUrl l'adresse pour faire une nouvelle demande
     * @return le texte à envoyer
     */
    static String foundElsewhere(String requestUrl) {
        return "باهي، يعطيك الصحة 🙏 كي تلوّج على قطعة أخرى، اكتب طلبك هنا: " + requestUrl + SIGNATURE;
    }

    /**
     * Réponse à l'acheteur qui cherche encore : sa demande reste ouverte.
     *
     * @param followUrl l'adresse de la page « Ma demande »
     * @return le texte à envoyer
     */
    static String stillLooking(String followUrl) {
        return "باهي، الطلب متاعك مازال مفتوح. كي بيّاع آخر يقول «عندي» يجيك ميساج.\nتنجم تتبّع طلبك هنا: " + followUrl + SIGNATURE;
    }
}
