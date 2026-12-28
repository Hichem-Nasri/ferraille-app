package tn.ferraille.story;

import org.junit.jupiter.api.Test;
import tn.ferraille.story.StoryRules.SellerStories;
import tn.ferraille.story.StoryRules.StoryRow;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StoryRulesTest {

    private static byte[] head(String hex) {
        byte[] out = new byte[12];
        for (int i = 0; i < hex.length() / 2 && i < 12; i++) {
            out[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    private static byte[] isoMedia(String brand) {
        byte[] out = new byte[12];
        out[3] = 0x20;
        System.arraycopy("ftyp".getBytes(StandardCharsets.US_ASCII), 0, out, 4, 4);
        System.arraycopy(brand.getBytes(StandardCharsets.US_ASCII), 0, out, 8, 4);
        return out;
    }

    @Test
    void reconnaitLesPhotosEtLesVideos() {
        // Étant donné les premiers octets d'un JPEG, d'un MP4, d'un MOV d'iPhone et d'une vidéo WebM
        byte[] jpeg = head("FFD8FFE0");
        byte[] mp4 = isoMedia("isom");
        byte[] mov = isoMedia("qt  ");
        byte[] webm = head("1A45DFA3");

        // Quand on détecte leur type
        // Alors la photo et les trois vidéos sont reconnues
        assertThat(StoryRules.detectKind(jpeg)).isEqualTo("PHOTO");
        assertThat(StoryRules.detectKind(mp4)).isEqualTo("VIDEO");
        assertThat(StoryRules.detectKind(mov)).isEqualTo("VIDEO");
        assertThat(StoryRules.detectKind(webm)).isEqualTo("VIDEO");
    }

    @Test
    void refuseLesPhotosHeicEtLesFichiersInconnus() {
        // Étant donné une photo HEIC d'iPhone et un PDF
        byte[] heic = isoMedia("heic");
        byte[] pdf = "%PDF-1.7 abc".getBytes(StandardCharsets.US_ASCII);

        // Quand on détecte leur type
        // Alors aucun n'est accepté
        assertThat(StoryRules.detectKind(heic)).isNull();
        assertThat(StoryRules.detectKind(pdf)).isNull();
        assertThat(StoryRules.detectKind(new byte[3])).isNull();
    }

    @Test
    void nettoieEtCoupeLaLegende() {
        // Étant donné une légende sur plusieurs lignes et une légende trop longue
        String multi = "  Moteur  Golf 6\n\ndispo   ";
        String longue = "x".repeat(200);

        // Quand on les nettoie
        // Alors la première tient sur une ligne et la seconde est coupée à 140 caractères
        assertThat(StoryRules.cleanCaption(multi)).isEqualTo("Moteur Golf 6 dispo");
        assertThat(StoryRules.cleanCaption(longue)).hasSize(140);
        assertThat(StoryRules.cleanCaption("   ")).isNull();
    }

    @Test
    void regroupeParVendeurLePlusRecentEnPremier() {
        // Étant donné deux stories du vendeur 1 et une plus récente du vendeur 2
        Instant t = Instant.parse("2026-12-28T10:00:00Z");
        List<StoryRow> rows = List.of(
                new StoryRow(1, 1, "Najem", null, "PHOTO", "/a.jpg", null, null, null, t),
                new StoryRow(2, 2, "Foued", null, "VIDEO", "/b.mp4", "/b_p.jpg", "Phare", 9L, t.plusSeconds(60)),
                new StoryRow(3, 1, "Najem", null, "PHOTO", "/c.jpg", null, null, null, t.plusSeconds(30)));

        // Quand on les regroupe
        List<SellerStories> groups = StoryRules.group(rows);

        // Alors le vendeur 2 passe en premier et les stories du vendeur 1 restent dans l'ordre
        assertThat(groups).extracting(SellerStories::sellerId).containsExactly(2L, 1L);
        assertThat(groups.get(1).stories()).extracting(s -> s.id()).containsExactly(1L, 3L);
        assertThat(groups.get(0).stories().get(0).listingId()).isEqualTo(9L);
    }

    @Test
    void limiteLaVideoATrenteSecondesEnMp4Lisible() {
        // Étant donné une vidéo reçue
        // Quand on prépare la commande de conversion
        List<String> command = StoryRules.transcodeCommand("/in.src", "/out.mp4");

        // Alors elle coupe à 30 secondes, encode en H.264 et place l'index au début du fichier
        assertThat(command).containsSubsequence("-t", "30");
        assertThat(command).containsSubsequence("-c:v", "libx264");
        assertThat(command).containsSubsequence("-movflags", "+faststart");
        assertThat(command.get(command.size() - 1)).isEqualTo("/out.mp4");
    }
}
