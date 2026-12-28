package tn.ferraille.upload;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tn.ferraille.common.ApiException;
import tn.ferraille.config.FerrailleProperties;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class UploadController {

    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp");

    private static final long MAX_PHOTO_BYTES = 10L * 1024 * 1024;

    private final FerrailleProperties properties;
    private final ImageVariants imageVariants;

    public record UploadResponse(List<String> urls) {
    }

    @PostMapping("/api/uploads")
    @ResponseStatus(HttpStatus.CREATED)
    public UploadResponse upload(@RequestParam("files") List<MultipartFile> files) throws IOException {
        if (files.isEmpty() || files.size() > 8) {
            throw ApiException.badRequest("Entre 1 et 8 photos");
        }
        String folder = YearMonth.now().toString();
        Path dir = Path.of(properties.uploadDir()).toAbsolutePath().normalize().resolve(folder);
        Files.createDirectories(dir);
        List<String> urls = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file.getSize() > MAX_PHOTO_BYTES) {
                throw ApiException.badRequest("Photo trop lourde (10 Mo maximum)");
            }
            String extension = EXTENSIONS.get(file.getContentType());
            if (extension == null || !looksLikeImage(file)) {
                throw ApiException.badRequest("Format accepté : JPG, PNG ou WebP");
            }
            String name = UUID.randomUUID() + "." + extension;
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, dir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
            imageVariants.generate(dir.resolve(name));
            urls.add("/uploads/" + folder + "/" + name);
        }
        return new UploadResponse(urls);
    }

    /**
     * Enregistre une image reçue par un autre canal que le navigateur, par exemple WhatsApp.
     *
     * @param bytes       le contenu de l'image
     * @param contentType le type annoncé
     * @return l'adresse de l'image, ou {@code null} si ce n'est pas une image acceptée
     * @throws IOException si l'écriture échoue
     */
    public String store(byte[] bytes, String contentType) throws IOException {
        String type = contentType == null ? "" : contentType.split(";")[0].trim();
        String extension = EXTENSIONS.get(type);
        if (extension == null || bytes == null || bytes.length < 12 || bytes.length > 10L * 1024 * 1024
                || !looksLikeImage(bytes)) {
            return null;
        }
        String folder = YearMonth.now().toString();
        Path dir = Path.of(properties.uploadDir()).toAbsolutePath().normalize().resolve(folder);
        Files.createDirectories(dir);
        String name = UUID.randomUUID() + "." + extension;
        Files.write(dir.resolve(name), bytes);
        imageVariants.generate(dir.resolve(name));
        return "/uploads/" + folder + "/" + name;
    }

    /**
     * Photo jointe à une demande de pièce, possible sans compte : une seule image à la fois.
     *
     * @param file la photo de la pièce ou de la carte grise
     * @return l'adresse de l'image enregistrée
     * @throws IOException si l'écriture échoue
     */
    @PostMapping("/api/uploads/demande")
    @ResponseStatus(HttpStatus.CREATED)
    public UploadResponse uploadRequestPhoto(@RequestParam("file") MultipartFile file) throws IOException {
        if (file.getSize() > 8L * 1024 * 1024) {
            throw ApiException.badRequest("Photo trop lourde (8 Mo maximum)");
        }
        return upload(List.of(file));
    }

    private boolean looksLikeImage(MultipartFile file) throws IOException {
        byte[] head = new byte[12];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.readNBytes(head, 0, head.length);
        }
        return looksLikeImage(java.util.Arrays.copyOf(head, read));
    }

    private static boolean looksLikeImage(byte[] head) {
        int read = Math.min(head.length, 12);
        if (read < 4) {
            return false;
        }
        boolean jpeg = (head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xD8;
        boolean png = (head[0] & 0xFF) == 0x89 && head[1] == 'P' && head[2] == 'N' && head[3] == 'G';
        boolean webp = read >= 12 && head[0] == 'R' && head[1] == 'I' && head[2] == 'F' && head[3] == 'F'
                && head[8] == 'W' && head[9] == 'E' && head[10] == 'B' && head[11] == 'P';
        return jpeg || png || webp;
    }
}
