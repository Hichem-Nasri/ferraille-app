package tn.ferraille.qr;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

/**
 * Dessine l'affiche à imprimer d'une casse : son nom, sa ville et le QR code qui mène à sa page.
 */
public final class PosterRenderer {

    /**
     * Largeur de l'affiche en pixels, format A4 à 150 dpi.
     */
    public static final int WIDTH = 1240;

    /**
     * Hauteur de l'affiche en pixels, format A4 à 150 dpi.
     */
    public static final int HEIGHT = 1754;

    private static final Color DARK = new Color(15, 59, 46);
    private static final Color LIME = new Color(200, 242, 106);
    private static final Color SOFT = new Color(223, 233, 220);
    private static final Color GREY = new Color(61, 90, 80);

    private static final Font REGULAR = load("/fonts/DejaVuSans.ttf");
    private static final Font BOLD = load("/fonts/DejaVuSans-Bold.ttf");

    private PosterRenderer() {
    }

    /**
     * Dessine l'affiche en PNG.
     *
     * @param qr   modules du QR code, vrai pour un module noir
     * @param name nom affiché de la casse
     * @param city ville, peut être vide
     * @return l'image PNG
     */
    public static byte[] png(boolean[][] qr, String name, String city) {
        BufferedImage img = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setColor(DARK);
        g.fillRect(0, 0, WIDTH, HEIGHT);

        g.setColor(LIME);
        g.fill(new RoundRectangle2D.Double(90, 70, 110, 110, 56, 56));
        g.setColor(DARK);
        centered(g, "F", BOLD, 78, 145, 152);
        g.setColor(LIME);
        left(g, "Ferraille", BOLD, 76, 222, 152);
        g.setColor(SOFT);
        right(g, "ferraille-tn.com", REGULAR, 34, WIDTH - 90, 140);

        g.setColor(Color.WHITE);
        centered(g, "تلوّج على قطعة ؟", BOLD, 96, WIDTH / 2.0, 360);
        g.setColor(LIME);
        centered(g, "سكاني الكود وشوف القطايع الكل متاعنا", BOLD, 50, WIDTH / 2.0, 460);

        int box = 660;
        int bx = (WIDTH - box) / 2;
        int by = 530;
        int boxH = 820;
        g.setColor(LIME);
        g.fill(new RoundRectangle2D.Double(bx - 14, by - 14, box + 28, boxH + 28, 120, 120));
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Double(bx, by, box, boxH, 96, 96));
        drawQr(g, qr, bx + 40, by + 40, box - 80);

        String label = fit(g, name == null ? "" : name.trim(), BOLD, 50, box - 60);
        g.setColor(DARK);
        centered(g, label, BOLD, size(g, label, BOLD, 50, box - 60), WIDTH / 2.0, by + box + 45);
        String where = city == null || city.isBlank() ? "Casse" : "Casse · " + city.trim();
        g.setColor(GREY);
        centered(g, fit(g, where, REGULAR, 34, box - 60), REGULAR, 34, WIDTH / 2.0, by + box + 105);

        g.setColor(SOFT);
        centered(g, "Scannez avec l’appareil photo pour voir toutes nos pièces", REGULAR, 36, WIDTH / 2.0, 1440);
        centered(g, "et contacter directement sur WhatsApp", REGULAR, 36, WIDTH / 2.0, 1492);

        g.setColor(LIME);
        g.fillRect(0, HEIGHT - 190, WIDTH, 190);
        g.setColor(DARK);
        centered(g, "ما لقيتش القطعة ؟ اعمل طلبك والبيّاعة يكلّموك", BOLD, 40, WIDTH / 2.0, HEIGHT - 112);
        centered(g, "Pièces auto d’occasion partout en Tunisie · 0 % commission", BOLD, 30, WIDTH / 2.0, HEIGHT - 50);
        g.dispose();
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(img, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void drawQr(Graphics2D g, boolean[][] qr, int x, int y, int size) {
        int n = qr.length;
        int quiet = 2;
        double cell = (double) size / (n + 2 * quiet);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setColor(Color.BLACK);
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                if (qr[r][c]) {
                    int x0 = (int) Math.round(x + (c + quiet) * cell);
                    int y0 = (int) Math.round(y + (r + quiet) * cell);
                    int x1 = (int) Math.round(x + (c + quiet + 1) * cell);
                    int y1 = (int) Math.round(y + (r + quiet + 1) * cell);
                    g.fillRect(x0, y0, x1 - x0, y1 - y0);
                }
            }
        }
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    private static TextLayout layout(Graphics2D g, String text, Font font, float size) {
        FontRenderContext frc = g.getFontRenderContext();
        return new TextLayout(text.isEmpty() ? " " : text, font.deriveFont(size), frc);
    }

    private static void centered(Graphics2D g, String text, Font font, float size, double cx, double baseline) {
        TextLayout t = layout(g, text, font, size);
        t.draw(g, (float) (cx - t.getAdvance() / 2), (float) baseline);
    }

    private static void left(Graphics2D g, String text, Font font, float size, double x, double baseline) {
        layout(g, text, font, size).draw(g, (float) x, (float) baseline);
    }

    private static void right(Graphics2D g, String text, Font font, float size, double x, double baseline) {
        TextLayout t = layout(g, text, font, size);
        t.draw(g, (float) (x - t.getAdvance()), (float) baseline);
    }

    private static float size(Graphics2D g, String text, Font font, float max, double width) {
        float s = max;
        while (s > 28 && layout(g, text, font, s).getAdvance() > width) {
            s -= 2;
        }
        return s;
    }

    private static String fit(Graphics2D g, String text, Font font, float max, double width) {
        String t = text;
        while (t.length() > 4 && layout(g, t, font, Math.min(max, 28)).getAdvance() > width) {
            t = t.substring(0, t.length() - 2) + "…";
        }
        return t;
    }

    private static Font load(String path) {
        try (InputStream in = PosterRenderer.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Police introuvable : " + path);
            }
            return Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (IOException | FontFormatException e) {
            throw new IllegalStateException("Police illisible : " + path, e);
        }
    }
}
