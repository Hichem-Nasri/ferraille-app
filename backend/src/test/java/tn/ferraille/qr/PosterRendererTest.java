package tn.ferraille.qr;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;

class PosterRendererTest {

    @Test
    void afficheA4AvecLeQrCode() throws Exception {
        // Étant donné le lien de la page d'une casse
        boolean[][] qr = QrMatrix.encode("https://ferraille-tn.com/casse/348?src=qr-casse");
        // Quand on dessine son affiche
        byte[] png = PosterRenderer.png(qr, "كاسّة الهادي", "Sfax");
        // Alors on obtient une image A4 avec un QR code carré, noir au coin
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
        assertThat(qr.length).isEqualTo(qr[0].length).isGreaterThan(20);
        assertThat(qr[0][0]).isTrue();
        assertThat(img.getWidth()).isEqualTo(PosterRenderer.WIDTH);
        assertThat(img.getHeight()).isEqualTo(PosterRenderer.HEIGHT);
    }

    @Test
    void nomTresLongSansErreur() {
        // Étant donné une casse au nom très long et sans ville
        boolean[][] qr = QrMatrix.encode("https://ferraille-tn.com/casse/1?src=qr-casse");
        // Quand on dessine son affiche
        byte[] png = PosterRenderer.png(qr, "Casse auto pièces détachées toutes marques import Europe ".repeat(3), null);
        // Alors l'image est produite
        assertThat(png.length).isGreaterThan(10_000);
    }
}
