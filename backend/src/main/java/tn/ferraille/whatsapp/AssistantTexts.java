package tn.ferraille.whatsapp;

/**
 * Messages envoyés automatiquement sur WhatsApp par l'assistant de Ferraille.
 */
final class AssistantTexts {

    static final String SIGNATURE = "\nفريق Ferraille";

    private AssistantTexts() {
    }

    static String askListingDetails() {
        return "مزيان 👍 توّا ابعثلنا في ميساج: الكرهبة + القطعة + السوم.\nمثال: Clio 3 فنار قدّامي يسار 80 DT";
    }

    static String askListingDetailsAgain() {
        return "ما فهمتش الكرهبة ولا القطعة 🙏 عاود ابعثها هكا:\nPeugeot 208 ألترناتور 150 DT";
    }

    static String published(String link, String editLink) {
        return "✅ تنشرت القطعة متاعك على Ferraille:\n" + link
                + "\nتنجم تزيد تصاور توّا. باش تبدّل ولا تنحّي القطعة: " + editLink + SIGNATURE;
    }

    static String publishFailed(String reason) {
        return "ما نجمناش ننشرو القطعة 🙏 " + (reason == null ? "" : reason) + SIGNATURE;
    }

    static String register(String sellUrl) {
        return "مرحبا بيك 👋 باش تنشر قطعك على Ferraille، سجّل مرّة وحدة هنا (دقيقة برك):\n" + sellUrl
                + "\nومن بعد ابعثلنا التصاور هنا مباشرة." + SIGNATURE;
    }

    static String photoFailed() {
        return "ما نجمتش نحلّ التصويرة 🙏 عاود ابعثها.";
    }

    static String askCar() {
        return "مرحبا بيك في Ferraille 👋 نعاونوك تلقى القطعة.\nشنوّة الكرهبة؟ (الماركة، الموديل والعام)\nمثال: Peugeot 208 2015";
    }

    static String askCarAgain() {
        return "ما فهمتش الكرهبة 🙏 اكتب الماركة والموديل، مثال: Renault Clio 2012";
    }

    static String askPart() {
        return "باهي 👍 شنوّة القطعة اللي تلوّج عليها؟";
    }

    static String askCity() {
        return "وفي أنا ولاية إنت؟";
    }

    static String requestSent(int sellers) {
        if (sellers <= 0) {
            return "✅ تسجّل طلبك. كي يتوفّر بيّاع عندو القطعة نبعثولك رقمو هنا." + SIGNATURE;
        }
        return "✅ بعثنا طلبك لـ " + sellers + " بيّاع. كي واحد يقول عندو القطعة، نبعثولك رقمو هنا." + SIGNATURE;
    }

    static String requestFailed(String reason) {
        return "ما نجمناش نسجّلو الطلب 🙏 " + (reason == null ? "" : reason) + SIGNATURE;
    }

    static String cancelled() {
        return "تمّ الإلغاء 👍 كي تحتاج قطعة ابعثلنا من جديد." + SIGNATURE;
    }

    static String requestsPaused() {
        return "تمّ 👍 ما عادش نبعثولك طلبات الشراية. كي تحب ترجع تقبلهم ابعث «start»." + SIGNATURE;
    }

    static String requestsResumed() {
        return "مرحبا بيك من جديد 👍 باش توصلك طلبات الشراية اللي تهمّك." + SIGNATURE;
    }
}
