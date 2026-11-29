package tn.ferraille.upload;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import tn.ferraille.config.FerrailleProperties;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Génère des versions allégées des photos envoyées : une vignette pour les listes
 * et une version moyenne pour les fiches, en respectant l'orientation EXIF des photos de téléphone.
 */
@Component
@RequiredArgsConstructor
public class ImageVariants implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ImageVariants.class);

    /** Suffixe et taille maximale (plus grand côté, en pixels) de chaque variante. */
    public enum Variant {
        THUMB("_t", 480, 0.78f),
        MEDIUM("_m", 1280, 0.80f);

        final String suffix;
        final int maxSide;
        final float quality;

        Variant(String suffix, int maxSide, float quality) {
            this.suffix = suffix;
            this.maxSide = maxSide;
            this.quality = quality;
        }
    }

    private final FerrailleProperties properties;

    @Override
    public void run(ApplicationArguments args) {
        Thread worker = new Thread(this::backfill, "image-variants");
        worker.setDaemon(true);
        worker.start();
    }

    /**
     * Crée les variantes manquantes pour toutes les photos déjà présentes.
     */
    void backfill() {
        Path root = Path.of(properties.uploadDir()).toAbsolutePath().normalize();
        if (!Files.isDirectory(root)) {
            return;
        }
        List<Path> originals;
        try (Stream<Path> files = Files.walk(root)) {
            originals = files.filter(Files::isRegularFile).filter(ImageVariants::isOriginal).toList();
        } catch (IOException e) {
            log.warn("Parcours des photos impossible", e);
            return;
        }
        int created = 0;
        for (Path original : originals) {
            if (!Files.exists(variantPath(original, Variant.THUMB)) || !Files.exists(variantPath(original, Variant.MEDIUM))) {
                if (generate(original)) {
                    created++;
                }
            }
        }
        if (created > 0) {
            log.info("Variantes de photos créées pour {} fichiers", created);
        }
    }

    /**
     * Crée la vignette et la version moyenne d'une photo. Retourne false si l'image n'a pas pu être lue.
     */
    public boolean generate(Path original) {
        try {
            BufferedImage source = ImageIO.read(original.toFile());
            if (source == null) {
                return false;
            }
            BufferedImage oriented = orient(source, exifOrientation(original));
            for (Variant v : Variant.values()) {
                Path target = variantPath(original, v);
                if (!Files.exists(target)) {
                    writeJpeg(scale(oriented, v.maxSide), target, v.quality);
                }
            }
            return true;
        } catch (IOException | RuntimeException e) {
            log.warn("Variante impossible pour {}: {}", original.getFileName(), e.getMessage());
            return false;
        }
    }

    static boolean isOriginal(Path path) {
        String name = path.getFileName().toString().toLowerCase();
        return name.matches("[0-9a-f-]{36}\\.(jpg|jpeg|png)");
    }

    static Path variantPath(Path original, Variant variant) {
        String name = original.getFileName().toString();
        String stem = name.substring(0, name.lastIndexOf('.'));
        return original.resolveSibling(stem + variant.suffix + ".jpg");
    }

    private static BufferedImage scale(BufferedImage image, int maxSide) {
        int w = image.getWidth();
        int h = image.getHeight();
        double ratio = Math.min(1.0, (double) maxSide / Math.max(w, h));
        int tw = Math.max(1, (int) Math.round(w * ratio));
        int th = Math.max(1, (int) Math.round(h * ratio));
        BufferedImage current = toRgb(image);
        while (current.getWidth() / 2 >= tw && current.getHeight() / 2 >= th) {
            current = draw(current, current.getWidth() / 2, current.getHeight() / 2);
        }
        return current.getWidth() == tw && current.getHeight() == th ? current : draw(current, tw, th);
    }

    private static BufferedImage draw(BufferedImage src, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    private static BufferedImage toRgb(BufferedImage src) {
        if (src.getType() == BufferedImage.TYPE_INT_RGB) {
            return src;
        }
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(java.awt.Color.WHITE);
        g.fillRect(0, 0, src.getWidth(), src.getHeight());
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    private static BufferedImage orient(BufferedImage src, int orientation) {
        if (orientation != 3 && orientation != 6 && orientation != 8) {
            return src;
        }
        BufferedImage rgb = toRgb(src);
        int w = rgb.getWidth();
        int h = rgb.getHeight();
        boolean swap = orientation != 3;
        BufferedImage out = new BufferedImage(swap ? h : w, swap ? w : h, BufferedImage.TYPE_INT_RGB);
        AffineTransform t = new AffineTransform();
        switch (orientation) {
            case 3 -> {
                t.translate(w, h);
                t.rotate(Math.PI);
            }
            case 6 -> {
                t.translate(h, 0);
                t.rotate(Math.PI / 2);
            }
            default -> {
                t.translate(0, w);
                t.rotate(-Math.PI / 2);
            }
        }
        Graphics2D g = out.createGraphics();
        g.drawImage(rgb, t, null);
        g.dispose();
        return out;
    }

    private static void writeJpeg(BufferedImage image, Path target, float quality) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        try (ImageOutputStream out = ImageIO.createImageOutputStream(tmp.toFile())) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(quality);
            writer.setOutput(out);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    static int exifOrientation(Path file) {
        try {
            byte[] head;
            try (var in = Files.newInputStream(file)) {
                head = in.readNBytes(128 * 1024);
            }
            return exifOrientation(head);
        } catch (IOException e) {
            return 1;
        }
    }

    static int exifOrientation(byte[] data) {
        if (data.length < 4 || (data[0] & 0xFF) != 0xFF || (data[1] & 0xFF) != 0xD8) {
            return 1;
        }
        int pos = 2;
        while (pos + 4 <= data.length) {
            if ((data[pos] & 0xFF) != 0xFF) {
                return 1;
            }
            int marker = data[pos + 1] & 0xFF;
            int length = ((data[pos + 2] & 0xFF) << 8) | (data[pos + 3] & 0xFF);
            if (marker == 0xDA || length < 2) {
                return 1;
            }
            int start = pos + 4;
            if (marker == 0xE1 && start + 14 <= data.length
                    && data[start] == 'E' && data[start + 1] == 'x' && data[start + 2] == 'i' && data[start + 3] == 'f') {
                return readTiffOrientation(data, start + 6, Math.min(data.length, pos + 2 + length));
            }
            pos += 2 + length;
        }
        return 1;
    }

    private static int readTiffOrientation(byte[] data, int tiff, int end) {
        if (tiff + 8 > end) {
            return 1;
        }
        ByteBuffer buf = ByteBuffer.wrap(data, 0, end);
        if (data[tiff] == 'I' && data[tiff + 1] == 'I') {
            buf.order(ByteOrder.LITTLE_ENDIAN);
        } else if (data[tiff] == 'M' && data[tiff + 1] == 'M') {
            buf.order(ByteOrder.BIG_ENDIAN);
        } else {
            return 1;
        }
        int ifd = tiff + buf.getInt(tiff + 4);
        if (ifd + 2 > end) {
            return 1;
        }
        int entries = buf.getShort(ifd) & 0xFFFF;
        for (int i = 0; i < entries; i++) {
            int entry = ifd + 2 + i * 12;
            if (entry + 12 > end) {
                return 1;
            }
            if ((buf.getShort(entry) & 0xFFFF) == 0x0112) {
                int value = buf.getShort(entry + 8) & 0xFFFF;
                return value >= 1 && value <= 8 ? value : 1;
            }
        }
        return 1;
    }
}
