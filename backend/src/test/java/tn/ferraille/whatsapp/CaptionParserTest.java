package tn.ferraille.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import tn.ferraille.listing.Category;

class CaptionParserTest {

    private static final List<CaptionParser.Vehicle> CONNUS = List.of(
            new CaptionParser.Vehicle("Renault", "Clio"),
            new CaptionParser.Vehicle("Peugeot", "208"),
            new CaptionParser.Vehicle("Peugeot", "206+"),
            new CaptionParser.Vehicle("Volkswagen", "Golf 6"));

    @Test
    void unTexteFrancaisCompletEstLu() {
        // Étant donné le texte d'un vendeur avec modèle, génération, pièce et prix
        String texte = "Clio 3 phare avant gauche 80 DT";

        // Quand on le lit
        CaptionParser.Parsed p = CaptionParser.parse(texte, CONNUS);

        // Alors on obtient le véhicule, la pièce, le prix et la catégorie
        assertThat(p.make()).isEqualTo("Renault");
        assertThat(p.model()).isEqualTo("Clio 3");
        assertThat(p.part()).isEqualTo("Phare avant gauche");
        assertThat(p.price()).isEqualByComparingTo(new BigDecimal("80"));
        assertThat(p.category()).isEqualTo(Category.ECLAIRAGE);
        assertThat(CaptionParser.title(p)).isEqualTo("Phare avant gauche Renault Clio 3");
    }

    @Test
    void unTexteEnArabeAvecAnneeEstLu() {
        // Étant donné un texte en tunisien avec l'année et le prix en dinars
        String texte = "206+ boite vitesse 2010 بـ 300 دينار";

        // Quand on le lit
        CaptionParser.Parsed p = CaptionParser.parse(texte, CONNUS);

        // Alors l'année et le prix sont séparés de la pièce
        assertThat(p.make()).isEqualTo("Peugeot");
        assertThat(p.model()).isEqualTo("206+");
        assertThat(p.year()).isEqualTo(2010);
        assertThat(p.price()).isEqualByComparingTo(new BigDecimal("300"));
        assertThat(p.part()).isEqualTo("Boite vitesse");
        assertThat(p.category()).isEqualTo(Category.TRANSMISSION);
    }

    @Test
    void uneMarqueSuivieDUnModeleInconnuEstAcceptee() {
        // Étant donné une marque connue et un modèle absent du site
        String texte = "Kia Picanto rétroviseur droit";

        // Quand on le lit
        CaptionParser.Parsed p = CaptionParser.parse(texte, CONNUS);

        // Alors le mot suivant la marque devient le modèle
        assertThat(p.hasVehicle()).isTrue();
        assertThat(p.model()).isEqualTo("Picanto");
        assertThat(p.price()).isNull();
    }

    @Test
    void sansVoitureLaLectureLeSignale() {
        // Étant donné un texte sans voiture, ou une marque suivie directement de la pièce
        // Quand on les lit
        CaptionParser.Parsed sansVoiture = CaptionParser.parse("pare-choc arrière", CONNUS);
        CaptionParser.Parsed sansModele = CaptionParser.parse("Peugeot phare 50 dt", CONNUS);

        // Alors le véhicule est incomplet
        assertThat(sansVoiture.hasVehicle()).isFalse();
        assertThat(sansModele.hasVehicle()).isFalse();
        assertThat(sansModele.part()).isEqualTo("Phare");
    }
}
