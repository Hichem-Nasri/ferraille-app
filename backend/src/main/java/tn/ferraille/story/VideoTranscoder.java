package tn.ferraille.story;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Convertit les vidéos des stories avec ffmpeg, une à la fois pour ménager le serveur.
 */
@Component
public class VideoTranscoder {

    private static final Logger log = LoggerFactory.getLogger(VideoTranscoder.class);
    private static final long TIMEOUT_MINUTES = 4;

    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "story-video");
        t.setDaemon(true);
        return t;
    });

    /**
     * Résultat d'une conversion.
     *
     * @param video  vidéo MP4 produite, ou {@code null} en cas d'échec
     * @param poster image d'attente, ou {@code null} si elle n'a pas pu être extraite
     */
    public record Result(Path video, Path poster) {
    }

    /**
     * Met une vidéo en file de conversion ; le fichier source est supprimé ensuite.
     *
     * @param source fichier reçu du navigateur
     * @param stem   nom de base des fichiers produits, dans le même dossier
     * @param done   appelé avec le résultat
     */
    public void submit(Path source, String stem, Consumer<Result> done) {
        worker.submit(() -> {
            Result result = convert(source, stem);
            try {
                done.accept(result);
            } catch (RuntimeException e) {
                log.warn("Enregistrement de la story vidéo impossible : {}", e.getMessage());
            }
        });
    }

    private Result convert(Path source, String stem) {
        Path video = source.resolveSibling(stem + ".mp4");
        Path poster = source.resolveSibling(stem + "_p.jpg");
        try {
            if (!run(StoryRules.transcodeCommand(source.toString(), video.toString())) || !Files.exists(video)) {
                Files.deleteIfExists(video);
                return new Result(null, null);
            }
            boolean hasPoster = run(StoryRules.posterCommand(video.toString(), poster.toString())) && Files.exists(poster);
            return new Result(video, hasPoster ? poster : null);
        } catch (IOException e) {
            log.warn("Conversion vidéo impossible : {}", e.getMessage());
            return new Result(null, null);
        } finally {
            try {
                Files.deleteIfExists(source);
            } catch (IOException e) {
                log.warn("Suppression du fichier source impossible : {}", e.getMessage());
            }
        }
    }

    private boolean run(List<String> command) throws IOException {
        Process process = new ProcessBuilder(command).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        try {
            if (!process.waitFor(TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                return false;
            }
            return process.exitValue() == 0;
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @PreDestroy
    void stop() {
        worker.shutdownNow();
    }
}
