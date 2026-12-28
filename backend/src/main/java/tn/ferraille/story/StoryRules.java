package tn.ferraille.story;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Règles des stories des vendeurs : type de fichier accepté, légende, regroupement par vendeur et commandes ffmpeg.
 */
final class StoryRules {

    static final int MAX_SECONDS = 30;
    static final int MAX_PER_DAY = 10;
    static final int REPORTS_TO_HIDE = 3;
    static final long MAX_PHOTO_BYTES = 10L * 1024 * 1024;
    static final long MAX_VIDEO_BYTES = 80L * 1024 * 1024;
    static final int CAPTION_LENGTH = 140;

    private StoryRules() {
    }

    /**
     * Story telle qu'elle sort de la base.
     *
     * @param id         identifiant
     * @param sellerId   vendeur
     * @param sellerName nom affiché du vendeur
     * @param avatarUrl  photo du vendeur
     * @param kind       PHOTO ou VIDEO
     * @param mediaUrl   adresse de la photo ou de la vidéo
     * @param posterUrl  image d'attente de la vidéo
     * @param caption    légende
     * @param listingId  annonce liée
     * @param createdAt  date de publication
     */
    record StoryRow(long id, long sellerId, String sellerName, String avatarUrl, String kind, String mediaUrl,
                    String posterUrl, String caption, Long listingId, Instant createdAt) {
    }

    /**
     * Story affichée dans la visionneuse.
     *
     * @param id        identifiant
     * @param kind      PHOTO ou VIDEO
     * @param mediaUrl  adresse de la photo ou de la vidéo
     * @param posterUrl image d'attente de la vidéo
     * @param caption   légende
     * @param listingId annonce liée
     * @param createdAt date de publication
     */
    record StoryItem(long id, String kind, String mediaUrl, String posterUrl, String caption, Long listingId,
                     Instant createdAt) {
    }

    /**
     * Stories d'un vendeur, un rond dans la barre de l'accueil.
     *
     * @param sellerId   vendeur
     * @param sellerName nom affiché
     * @param avatarUrl  photo du vendeur
     * @param stories    stories de la plus ancienne à la plus récente
     */
    record SellerStories(long sellerId, String sellerName, String avatarUrl, List<StoryItem> stories) {
    }

    /**
     * Reconnaît une photo ou une vidéo à partir de ses premiers octets.
     *
     * @param head premiers octets du fichier
     * @return PHOTO, VIDEO ou {@code null} si le format n'est pas accepté
     */
    static String detectKind(byte[] head) {
        if (head == null || head.length < 12) {
            return null;
        }
        boolean jpeg = (head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xD8;
        boolean png = (head[0] & 0xFF) == 0x89 && head[1] == 'P' && head[2] == 'N' && head[3] == 'G';
        boolean webp = head[0] == 'R' && head[1] == 'I' && head[2] == 'F' && head[3] == 'F'
                && head[8] == 'W' && head[9] == 'E' && head[10] == 'B' && head[11] == 'P';
        if (jpeg || png || webp) {
            return "PHOTO";
        }
        boolean isoMedia = head[4] == 'f' && head[5] == 't' && head[6] == 'y' && head[7] == 'p';
        boolean webm = (head[0] & 0xFF) == 0x1A && (head[1] & 0xFF) == 0x45 && (head[2] & 0xFF) == 0xDF
                && (head[3] & 0xFF) == 0xA3;
        if (isoMedia && !isImageBrand(head)) {
            return "VIDEO";
        }
        return webm ? "VIDEO" : null;
    }

    private static boolean isImageBrand(byte[] head) {
        String brand = new String(head, 8, 4, java.nio.charset.StandardCharsets.US_ASCII);
        return brand.startsWith("hei") || brand.startsWith("mif") || brand.startsWith("avi");
    }

    /**
     * Nettoie la légende saisie par le vendeur.
     *
     * @param raw texte saisi
     * @return légende sur une ligne, coupée à 140 caractères, ou {@code null} si vide
     */
    static String cleanCaption(String raw) {
        if (raw == null) {
            return null;
        }
        String clean = raw.replaceAll("\\s+", " ").trim();
        if (clean.isEmpty()) {
            return null;
        }
        return clean.length() > CAPTION_LENGTH ? clean.substring(0, CAPTION_LENGTH) : clean;
    }

    /**
     * Regroupe les stories par vendeur, le vendeur le plus récemment actif en premier.
     *
     * @param rows stories triées de la plus ancienne à la plus récente
     * @return un groupe par vendeur
     */
    static List<SellerStories> group(List<StoryRow> rows) {
        Map<Long, List<StoryRow>> bySeller = new LinkedHashMap<>();
        for (StoryRow row : rows) {
            bySeller.computeIfAbsent(row.sellerId(), k -> new ArrayList<>()).add(row);
        }
        List<SellerStories> groups = new ArrayList<>();
        for (List<StoryRow> list : bySeller.values()) {
            StoryRow first = list.get(0);
            List<StoryItem> items = list.stream()
                    .map(r -> new StoryItem(r.id(), r.kind(), r.mediaUrl(), r.posterUrl(), r.caption(), r.listingId(),
                            r.createdAt()))
                    .toList();
            groups.add(new SellerStories(first.sellerId(), first.sellerName(), first.avatarUrl(), items));
        }
        groups.sort((a, b) -> last(b).compareTo(last(a)));
        return groups;
    }

    private static Instant last(SellerStories group) {
        return group.stories().get(group.stories().size() - 1).createdAt();
    }

    /**
     * Commande qui convertit la vidéo reçue en MP4 lisible partout, 720 px de large au plus et 30 secondes au plus.
     *
     * @param input  fichier reçu
     * @param output fichier MP4 à produire
     * @return arguments de ffmpeg
     */
    static List<String> transcodeCommand(String input, String output) {
        return List.of("ffmpeg", "-y", "-v", "error", "-i", input, "-t", String.valueOf(MAX_SECONDS),
                "-vf", "scale='min(720,iw)':-2", "-c:v", "libx264", "-preset", "veryfast", "-crf", "28",
                "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "96k", "-movflags", "+faststart", output);
    }

    /**
     * Commande qui extrait l'image d'attente de la vidéo.
     *
     * @param video  vidéo convertie
     * @param poster image JPEG à produire
     * @return arguments de ffmpeg
     */
    static List<String> posterCommand(String video, String poster) {
        return List.of("ffmpeg", "-y", "-v", "error", "-ss", "0.5", "-i", video, "-frames:v", "1",
                "-vf", "scale='min(480,iw)':-2", poster);
    }
}
