package tn.ferraille.story;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import tn.ferraille.common.ApiException;
import tn.ferraille.config.FerrailleProperties;
import tn.ferraille.security.AuthenticatedUser;
import tn.ferraille.story.StoryRules.SellerStories;
import tn.ferraille.story.StoryRules.StoryRow;
import tn.ferraille.upload.UploadController;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Stories des vendeurs : photos et vidéos courtes visibles 24 heures en haut de l'accueil.
 */
@Service
public class StoryService {

    private static final Logger log = LoggerFactory.getLogger(StoryService.class);
    private static final String ACTIVE = """
            select s.id, s.seller_id, case when u.seller_type = 'PRO' and coalesce(trim(u.shop_name), '') <> '' then u.shop_name else u.full_name end as seller_name, u.avatar_url,
                   s.kind, s.media_url, s.poster_url, s.caption, s.listing_id, s.created_at
            from stories s join users u on u.id = s.seller_id
            where s.status = 'READY' and s.expires_at > now()""";

    /**
     * Story du vendeur connecté, y compris celles en cours de conversion.
     *
     * @param id        identifiant
     * @param kind      PHOTO ou VIDEO
     * @param status    PROCESSING, READY ou FAILED
     * @param mediaUrl  adresse du fichier
     * @param posterUrl image d'attente
     * @param caption   légende
     * @param views     nombre de vues
     * @param createdAt date de publication
     * @param expiresAt fin de visibilité
     */
    public record MyStory(long id, String kind, String status, String mediaUrl, String posterUrl, String caption,
                          int views, Instant createdAt, Instant expiresAt) {
    }

    private final JdbcTemplate jdbc;
    private final FerrailleProperties properties;
    private final UploadController uploads;
    private final VideoTranscoder transcoder;

    public StoryService(JdbcTemplate jdbc, FerrailleProperties properties, UploadController uploads,
                        VideoTranscoder transcoder) {
        this.jdbc = jdbc;
        this.properties = properties;
        this.uploads = uploads;
        this.transcoder = transcoder;
    }

    /**
     * Stories visibles, regroupées par vendeur.
     *
     * @return un groupe par vendeur, le plus récent en premier
     */
    public List<SellerStories> active() {
        List<StoryRow> rows = jdbc.query(ACTIVE + " order by s.created_at limit 300", this::row);
        return StoryRules.group(rows);
    }

    /**
     * Stories visibles d'un vendeur.
     *
     * @param sellerId vendeur
     * @return ses stories, ou une liste vide
     */
    public List<SellerStories> ofSeller(long sellerId) {
        return StoryRules.group(jdbc.query(ACTIVE + " and s.seller_id = ? order by s.created_at", this::row, sellerId));
    }

    /**
     * Stories du vendeur connecté publiées ces dernières 24 heures.
     *
     * @param user vendeur connecté
     * @return ses stories, la plus récente en premier
     */
    public List<MyStory> mine(AuthenticatedUser user) {
        return jdbc.query("""
                select id, kind, status, media_url, poster_url, caption, views, created_at, expires_at
                from stories where seller_id = ? and status in ('PROCESSING', 'READY', 'FAILED')
                  and created_at > now() - interval '1 day'
                order by created_at desc""",
                (rs, i) -> new MyStory(rs.getLong("id"), rs.getString("kind"), rs.getString("status"),
                        rs.getString("media_url"), rs.getString("poster_url"), rs.getString("caption"),
                        rs.getInt("views"), rs.getTimestamp("created_at").toInstant(),
                        rs.getTimestamp("expires_at").toInstant()),
                user.id());
    }

    /**
     * Publie une story photo ou vidéo ; une vidéo est convertie en arrière-plan.
     *
     * @param user      vendeur connecté
     * @param file      photo ou vidéo
     * @param caption   légende facultative
     * @param listingId annonce liée facultative, qui doit appartenir au vendeur
     * @return la story créée
     * @throws IOException si l'écriture du fichier échoue
     */
    public MyStory create(AuthenticatedUser user, MultipartFile file, String caption, Long listingId) throws IOException {
        Integer listings = jdbc.queryForObject(
                "select count(*) from listings where seller_id = ? and status = 'ACTIVE'", Integer.class, user.id());
        if (listings == null || listings == 0) {
            throw ApiException.forbidden("Publie d'abord une annonce pour ajouter une story");
        }
        Integer today = jdbc.queryForObject(
                "select count(*) from stories where seller_id = ? and created_at > now() - interval '1 day'",
                Integer.class, user.id());
        if (today != null && today >= StoryRules.MAX_PER_DAY) {
            throw ApiException.badRequest("10 stories par jour au maximum");
        }
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Choisis une photo ou une vidéo");
        }
        byte[] head;
        try (InputStream in = file.getInputStream()) {
            head = in.readNBytes(12);
        }
        String kind = StoryRules.detectKind(head);
        if (kind == null) {
            throw ApiException.badRequest("Format accepté : photo JPG, PNG, WebP ou vidéo MP4, MOV");
        }
        Long linked = null;
        if (listingId != null) {
            List<Long> own = jdbc.queryForList("select id from listings where id = ? and seller_id = ?", Long.class,
                    listingId, user.id());
            linked = own.isEmpty() ? null : own.get(0);
        }
        String text = StoryRules.cleanCaption(caption);
        return "PHOTO".equals(kind) ? createPhoto(user, file, text, linked) : createVideo(user, file, text, linked);
    }

    private MyStory createPhoto(AuthenticatedUser user, MultipartFile file, String caption, Long listingId)
            throws IOException {
        if (file.getSize() > StoryRules.MAX_PHOTO_BYTES) {
            throw ApiException.badRequest("Photo trop lourde (10 Mo maximum)");
        }
        String url = uploads.store(file.getBytes(), file.getContentType());
        if (url == null) {
            throw ApiException.badRequest("Format accepté : JPG, PNG ou WebP");
        }
        String medium = url.substring(0, url.lastIndexOf('.')) + "_m.jpg";
        String media = Files.exists(resolve(medium)) ? medium : url;
        long id = insert(user.id(), "PHOTO", "READY", media, null, caption, listingId);
        return find(id);
    }

    private MyStory createVideo(AuthenticatedUser user, MultipartFile file, String caption, Long listingId)
            throws IOException {
        if (file.getSize() > StoryRules.MAX_VIDEO_BYTES) {
            throw ApiException.badRequest("Vidéo trop lourde (80 Mo maximum)");
        }
        String folder = "stories/" + YearMonth.now();
        Path dir = root().resolve(folder);
        Files.createDirectories(dir);
        String stem = UUID.randomUUID().toString();
        Path source = dir.resolve(stem + ".src");
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, source, StandardCopyOption.REPLACE_EXISTING);
        }
        long id = insert(user.id(), "VIDEO", "PROCESSING", null, null, caption, listingId);
        transcoder.submit(source, stem, result -> {
            if (result.video() == null) {
                jdbc.update("update stories set status = 'FAILED' where id = ? and status = 'PROCESSING'", id);
                return;
            }
            String base = "/uploads/" + folder + "/";
            String poster = result.poster() == null ? null : base + result.poster().getFileName();
            int updated = jdbc.update("""
                    update stories set status = 'READY', media_url = ?, poster_url = ?, created_at = now(),
                           expires_at = now() + interval '1 day'
                    where id = ? and status = 'PROCESSING'""",
                    base + result.video().getFileName(), poster, id);
            if (updated == 0) {
                deleteQuietly(result.video());
                deleteQuietly(result.poster());
            }
        });
        return find(id);
    }

    /**
     * Retire une story ; réservé à son vendeur ou à l'administrateur.
     *
     * @param user utilisateur connecté
     * @param id   story à retirer
     */
    public void remove(AuthenticatedUser user, long id) {
        List<Long> owner = jdbc.queryForList("select seller_id from stories where id = ?", Long.class, id);
        if (owner.isEmpty()) {
            throw ApiException.notFound("Story introuvable");
        }
        if (!owner.get(0).equals(user.id()) && !"ADMIN".equals(user.role())) {
            throw ApiException.forbidden("Cette story n'est pas à toi");
        }
        retire(id, "REMOVED");
    }

    /**
     * Compte une vue.
     *
     * @param id story vue
     */
    public void view(long id) {
        jdbc.update("update stories set views = views + 1 where id = ? and status = 'READY'", id);
    }

    /**
     * Signale une story ; elle est masquée au troisième signalement.
     *
     * @param id story signalée
     */
    public void report(long id) {
        jdbc.update("update stories set reports = reports + 1 where id = ? and status = 'READY'", id);
        List<Integer> reports = jdbc.queryForList("select reports from stories where id = ?", Integer.class, id);
        if (!reports.isEmpty() && reports.get(0) >= StoryRules.REPORTS_TO_HIDE) {
            retire(id, "REMOVED");
        }
    }

    /**
     * Supprime les fichiers des stories expirées et marque en échec les conversions bloquées.
     */
    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT4M")
    public void cleanup() {
        jdbc.update("""
                update stories set status = 'FAILED'
                where status = 'PROCESSING' and created_at < now() - interval '30 minutes'""");
        List<Long> expired = jdbc.queryForList(
                "select id from stories where status = 'READY' and expires_at <= now()", Long.class);
        for (Long id : expired) {
            retire(id, "EXPIRED");
        }
    }

    private void retire(long id, String status) {
        List<String[]> files = jdbc.query("select media_url, poster_url from stories where id = ?",
                (rs, i) -> new String[]{rs.getString("media_url"), rs.getString("poster_url")}, id);
        jdbc.update("update stories set status = ? where id = ?", status, id);
        for (String[] pair : files) {
            for (String url : pair) {
                deleteWithVariants(url);
            }
        }
    }

    private void deleteWithVariants(String url) {
        if (url == null || !url.startsWith("/uploads/")) {
            return;
        }
        Path file = resolve(url);
        if (!file.startsWith(root())) {
            return;
        }
        String name = file.getFileName().toString();
        String stem = name.length() > 36 ? name.substring(0, 36) : name;
        try (Stream<Path> siblings = Files.list(file.getParent())) {
            siblings.filter(p -> p.getFileName().toString().startsWith(stem)).forEach(this::deleteQuietly);
        } catch (IOException e) {
            log.warn("Suppression des fichiers de story impossible : {}", e.getMessage());
        }
    }

    private void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("Suppression impossible : {}", e.getMessage());
        }
    }

    private long insert(long sellerId, String kind, String status, String media, String poster, String caption,
                        Long listingId) {
        return jdbc.queryForObject("""
                insert into stories (seller_id, kind, status, media_url, poster_url, caption, listing_id, expires_at)
                values (?, ?, ?, ?, ?, ?, ?, now() + interval '1 day') returning id""",
                Long.class, sellerId, kind, status, media, poster, caption, listingId);
    }

    private MyStory find(long id) {
        return jdbc.queryForObject("""
                select id, kind, status, media_url, poster_url, caption, views, created_at, expires_at
                from stories where id = ?""",
                (rs, i) -> new MyStory(rs.getLong("id"), rs.getString("kind"), rs.getString("status"),
                        rs.getString("media_url"), rs.getString("poster_url"), rs.getString("caption"),
                        rs.getInt("views"), rs.getTimestamp("created_at").toInstant(),
                        rs.getTimestamp("expires_at").toInstant()),
                id);
    }

    private StoryRow row(ResultSet rs, int i) throws SQLException {
        long listing = rs.getLong("listing_id");
        Long listingId = rs.wasNull() ? null : listing;
        Timestamp created = rs.getTimestamp("created_at");
        return new StoryRow(rs.getLong("id"), rs.getLong("seller_id"), rs.getString("seller_name"),
                rs.getString("avatar_url"), rs.getString("kind"), rs.getString("media_url"),
                rs.getString("poster_url"), rs.getString("caption"), listingId,
                created.toInstant());
    }

    private Path root() {
        return Path.of(properties.uploadDir()).toAbsolutePath().normalize();
    }

    private Path resolve(String url) {
        return root().resolve(url.substring("/uploads/".length())).normalize();
    }
}
