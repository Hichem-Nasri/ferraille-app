package tn.ferraille.vin;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class VinDecoderTest {

    @Test
    void unVinPeugeotDonneLaMarqueEtLAnnee() {
        // Étant donné un VIN Peugeot saisi avec des espaces
        String saisi = "vf3 cc 8hp0e w123456";

        // Quand on le lit en 2026
        VinDecoder.Decoded d = VinDecoder.decode(saisi, 2026);

        // Alors on obtient Peugeot et l'année 2014
        assertThat(d.vin()).isEqualTo("VF3CC8HP0EW123456");
        assertThat(d.make()).isEqualTo("Peugeot");
        assertThat(d.year()).isEqualTo(2014);
    }

    @Test
    void lAnneeChoisitLeCycleLePlusRecentPossible() {
        // Étant donné les codes d'année de deux cycles
        // Quand on les lit en 2026
        // Alors on garde l'année plausible la plus récente
        assertThat(VinDecoder.year('A', 2026)).isEqualTo(2010);
        assertThat(VinDecoder.year('Y', 2026)).isEqualTo(2000);
        assertThat(VinDecoder.year('5', 2026)).isEqualTo(2005);
        assertThat(VinDecoder.year('T', 2026)).isEqualTo(2026);
        assertThat(VinDecoder.year('V', 2026)).isEqualTo(2027);
    }

    @Test
    void unVinMalFormeEstRefuse() {
        // Étant donné des saisies qui ne sont pas des VIN
        // Quand on les lit
        // Alors aucune lecture n'est rendue
        assertThat(VinDecoder.decode("VF3CC8HP0EW12345", 2026)).isNull();
        assertThat(VinDecoder.decode("VF3CC8HP0EW12345O", 2026)).isNull();
        assertThat(VinDecoder.decode(null, 2026)).isNull();
    }

    @Test
    void unConstructeurInconnuGardeLeVin() {
        // Étant donné un VIN d'un constructeur absent de la liste
        // Quand on le lit
        VinDecoder.Decoded d = VinDecoder.decode("XYZ12345678901234", 2026);

        // Alors la marque est vide mais le VIN est conservé
        assertThat(d.make()).isNull();
        assertThat(d.vin()).isEqualTo("XYZ12345678901234");
    }
}
