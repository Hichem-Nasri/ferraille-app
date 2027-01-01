package tn.ferraille.seo;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class MetaCatalogTest {

    @Test
    void unePieceDevientUneLigneDuCatalogue() {
        // Étant donné une pièce avec deux photos et un titre contenant des guillemets
        MetaCatalog.Item item = new MetaCatalog.Item(220, "Radio \"Medianav\" Clio 4", "", new BigDecimal("300"),
                "https://ferraille-tn.com/piece/220/radio?src=fb-catalogue",
                List.of("https://ferraille-tn.com/uploads/a.jpg", "https://ferraille-tn.com/uploads/b.jpg"),
                "Renault", "Tunis");

        // Quand on construit la ligne
        String ligne = MetaCatalog.row(item);

        // Alors elle respecte le format attendu par Meta
        assertThat(ligne).startsWith("\"220\",\"Radio \"\"Medianav\"\" Clio 4\",")
                .contains(",in stock,used,\"300.000 TND\",")
                .contains("\"https://ferraille-tn.com/uploads/a.jpg\",\"https://ferraille-tn.com/uploads/b.jpg\"")
                .contains("\"Renault\"").contains("Tunis").endsWith(",5613");
    }

    @Test
    void sansPrixNiPhotoLaPieceEstExclue() {
        // Étant donné des pièces incomplètes
        // Quand on vérifie si elles peuvent entrer dans le catalogue
        // Alors seules celles avec prix et photo sont gardées
        assertThat(MetaCatalog.eligible(new BigDecimal("80"), 1)).isTrue();
        assertThat(MetaCatalog.eligible(null, 3)).isFalse();
        assertThat(MetaCatalog.eligible(new BigDecimal("80"), 0)).isFalse();
        assertThat(MetaCatalog.eligible(BigDecimal.ZERO, 2)).isFalse();
    }

    @Test
    void laMarqueNEstPasRepeteeDansLeTitre() {
        // Étant donné des titres qui contiennent déjà une partie du véhicule
        // Quand on complète le titre
        // Alors seul ce qui manque est ajouté
        assertThat(MetaCatalog.title("Démarreur BMW", "BMW", "Série 3")).isEqualTo("Démarreur BMW Série 3");
        assertThat(MetaCatalog.title("Turbo Clio", "Renault", "Clio")).isEqualTo("Turbo Clio Renault");
        assertThat(MetaCatalog.title("Phare avant", null, null)).isEqualTo("Phare avant");
    }

    @Test
    void lesAnnoncesAdminEtDemoSontExclues() {
        // Étant donné des vendeurs admin, démo et réels
        // Quand on vérifie s'ils peuvent apparaître dans le catalogue
        // Alors seuls les vendeurs réels sont gardés
        assertThat(MetaCatalog.realSeller(true, "admin@ferraille-tn.com")).isFalse();
        assertThat(MetaCatalog.realSeller(false, "casse@demo.ferraille.tn")).isFalse();
        assertThat(MetaCatalog.realSeller(false, "vendeur@gmail.com")).isTrue();
        assertThat(MetaCatalog.realSeller(false, null)).isTrue();
    }

    @Test
    void laLigneGoogleIndiqueQuUnePieceDOccasionNaPasDeReference() {
        // Étant donné une pièce publiable
        MetaCatalog.Item item = new MetaCatalog.Item(44, "Moteur 406", "", new BigDecimal("2500"),
                "https://ferraille-tn.com/piece/44/moteur?src=google-shopping",
                List.of("https://ferraille-tn.com/uploads/m.jpg"), "Peugeot", "Sfax");

        // Quand on construit la ligne du flux Google
        String ligne = MetaCatalog.googleRow(item);

        // Alors elle précise que c'est une pièce et ajoute la colonne identifier_exists à non
        assertThat(ligne).startsWith("\"44\",\"Moteur 406 - pièce d'occasion\",").endsWith(",5613,no");
        assertThat(MetaCatalog.GOOGLE_HEADER).endsWith(",google_product_category,identifier_exists");
    }

    @Test
    void unTitreQuiParleDejaDePieceNEstPasModifie() {
        // Étant donné des titres avec et sans le mot pièce
        // Quand on prépare le titre pour Google
        // Alors seul celui qui ne parle pas de pièce est complété
        assertThat(MetaCatalog.googleTitle("Bmw e 90 Série 3")).isEqualTo("Bmw e 90 Série 3 - pièce d'occasion");
        assertThat(MetaCatalog.googleTitle("Pièces 206")).isEqualTo("Pièces 206");
        assertThat(MetaCatalog.googleTitle("Lot de pieces Clio")).isEqualTo("Lot de pieces Clio");
    }
}
