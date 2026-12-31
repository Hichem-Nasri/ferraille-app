package tn.ferraille.seo;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PlateYearsTest {

    @Test
    void litLaSerieDansUnePlaqueComplete() {
        // Étant donné des saisies sous plusieurs formes
        String arabe = "245 تونس 1234";
        String latin = "245 TU 1234";
        String seule = " 230 ";

        // Quand on lit la série
        Integer a = PlateYears.parse(arabe);
        Integer b = PlateYears.parse(latin);
        Integer c = PlateYears.parse(seule);

        // Alors on obtient le nombre de gauche
        assertThat(a).isEqualTo(245);
        assertThat(b).isEqualTo(245);
        assertThat(c).isEqualTo(230);
        assertThat(PlateYears.parse("abc")).isNull();
    }

    @Test
    void dateUneSerieRecenteAuMoisPres() {
        // Étant donné la série 253, en cours en juillet 2025
        int series = 253;

        // Quand on l'estime
        PlateYears.Estimate e = PlateYears.estimate(series);

        // Alors on obtient juillet 2025, avec une bonne précision
        assertThat(e.year()).isEqualTo(2025);
        assertThat(e.month()).isEqualTo(7);
        assertThat(e.precise()).isTrue();
        assertThat(e.label()).contains("juillet 2025");
    }

    @Test
    void resteVagueSurLesSeriesAnciennes() {
        // Étant donné une série de 2014
        int series = 170;

        // Quand on l'estime
        PlateYears.Estimate e = PlateYears.estimate(series);

        // Alors on donne l'année à un an près sans mois
        assertThat(e.year()).isEqualTo(2014);
        assertThat(e.month()).isNull();
        assertThat(e.label()).contains("à un an près");
    }

    @Test
    void couvreLesBornes() {
        // Étant donné des séries hors de la plage connue
        PlateYears.Estimate ancienne = PlateYears.estimate(80);
        PlateYears.Estimate future = PlateYears.estimate(300);

        // Quand on regarde les estimations
        // Alors elles restent prudentes et la table va de la plus récente à la plus ancienne
        assertThat(ancienne.label()).contains("avant 2001");
        assertThat(future.label()).contains("très récente");
        assertThat(PlateYears.table().get(0).year()).isEqualTo(2026);
    }
}
