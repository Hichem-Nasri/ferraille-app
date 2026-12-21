package tn.ferraille.push;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Notifications push du navigateur (Web Push avec VAPID), sans contenu chiffré :
 * le service worker récupère le texte de la notification via {@link #inbox(String)}.
 */
@Service
public class PushService {

    private static final Logger log = LoggerFactory.getLogger(PushService.class);
    private static final Base64.Encoder B64URL = Base64.getUrlEncoder().withoutPadding();

    public record Inbox(String title, String body, String url) {
    }

    private final JdbcTemplate jdbc;
    private final tn.ferraille.mail.EmailService email;
    private final tn.ferraille.notification.NotificationService inbox;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private volatile String publicKey;
    private volatile PrivateKey privateKey;

    public PushService(JdbcTemplate jdbc, tn.ferraille.mail.EmailService email,
                       tn.ferraille.notification.NotificationService inbox) {
        this.jdbc = jdbc;
        this.email = email;
        this.inbox = inbox;
    }

    /**
     * Clé publique VAPID (point non compressé, base64url), créée et enregistrée au premier appel.
     */
    public synchronized String publicKey() {
        if (publicKey == null) {
            loadOrCreateKeys();
        }
        return publicKey;
    }

    public void subscribe(Long userId, String endpoint) {
        jdbc.update("""
                insert into push_subscriptions (user_id, endpoint) values (?, ?)
                on conflict (endpoint) do update set user_id = excluded.user_id""", userId, endpoint);
    }

    /**
     * Retrouve le vendeur derrière un lien de publication ou un lien de réponse à une demande,
     * pour qu'un vendeur sans compte puisse activer les notifications.
     *
     * @param publishToken  le jeton de publication sans compte, ou {@code null}
     * @param dispatchToken le jeton d'une demande envoyée au vendeur, ou {@code null}
     * @return l'identifiant du vendeur, ou {@code null} si aucun jeton n'est valide
     */
    public Long sellerForToken(String publishToken, String dispatchToken) {
        List<Long> ids = List.of();
        if (publishToken != null && publishToken.length() >= 16) {
            ids = jdbc.queryForList("select id from users where publish_token = ? and full_name <> 'Compte supprimé'",
                    Long.class, publishToken);
        }
        if (ids.isEmpty() && dispatchToken != null && dispatchToken.length() >= 8) {
            ids = jdbc.queryForList("select seller_id from request_dispatches where token = ?", Long.class, dispatchToken);
        }
        return ids.isEmpty() ? null : ids.get(0);
    }

    public void unsubscribe(String endpoint) {
        jdbc.update("delete from push_subscriptions where endpoint = ?", endpoint);
    }

    public boolean isSubscribed(Long userId) {
        Long n = jdbc.queryForObject("select count(*) from push_subscriptions where user_id = ?", Long.class, userId);
        return n != null && n > 0;
    }

    public Inbox inbox(String endpoint) {
        List<Inbox> rows = jdbc.query(
                "select last_title, last_body, last_url from push_subscriptions where endpoint = ?",
                (rs, i) -> new Inbox(rs.getString(1), rs.getString(2), rs.getString(3)), endpoint);
        return rows.isEmpty() || rows.get(0).title() == null ? null : rows.get(0);
    }

    /**
     * Envoie une notification à tous les appareils d'un utilisateur, et par email s'il a une adresse.
     * Ne lève jamais d'exception.
     */
    public void notifyUser(Long userId, String title, String body, String url) {
        notifyUser(userId, title, body, url, true);
    }

    /**
     * Envoie une notification à tous les appareils d'un utilisateur, et par email seulement si demandé.
     * Ne lève jamais d'exception.
     *
     * @param withEmail vrai pour envoyer aussi la notification par email
     */
    public void notifyUser(Long userId, String title, String body, String url, boolean withEmail) {
        inbox.add(userId, title, body, url);
        if (withEmail) {
            email.notifyUser(userId, title, body, url);
        }
        notifyDevices(userId, title, body, url);
    }

    /**
     * Envoie une notification seulement aux appareils de l'utilisateur, sans la garder dans sa boîte du site ni
     * l'envoyer par email : pour les avis secondaires, regroupés ensuite dans le bilan de la semaine.
     * Ne lève jamais d'exception.
     */
    public void notifyDevices(Long userId, String title, String body, String url) {
        try {
            List<String> endpoints = jdbc.queryForList(
                    "select endpoint from push_subscriptions where user_id = ?", String.class, userId);
            if (endpoints.isEmpty()) {
                return;
            }
            jdbc.update("""
                    update push_subscriptions set last_title = ?, last_body = ?, last_url = ?, last_sent_at = now()
                    where user_id = ?""", cut(title, 120), cut(body, 300), cut(url, 300), userId);
            for (String endpoint : endpoints) {
                send(endpoint);
            }
        } catch (RuntimeException e) {
            log.warn("PUSH notification impossible pour l'utilisateur {}: {}", userId, e.getMessage());
        }
    }

    public void notifyAdmins(String title, String body, String url) {
        List<Long> admins = jdbc.queryForList("select id from users where role = 'ADMIN'", Long.class);
        admins.forEach(id -> notifyUser(id, title, body, url));
    }

    private void send(String endpoint) {
        try {
            URI uri = URI.create(endpoint);
            String audience = uri.getScheme() + "://" + uri.getHost() + (uri.getPort() > 0 ? ":" + uri.getPort() : "");
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(10))
                    .header("TTL", "86400")
                    .header("Urgency", "high")
                    .header("Authorization", "vapid t=" + jwt(audience) + ", k=" + publicKey())
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build();
            http.sendAsync(request, HttpResponse.BodyHandlers.discarding()).thenAccept(response -> {
                int status = response.statusCode();
                if (status == 404 || status == 410) {
                    unsubscribe(endpoint);
                } else if (status >= 400) {
                    log.warn("PUSH refusé par {} : {}", uri.getHost(), status);
                }
            });
        } catch (Exception e) {
            log.warn("PUSH envoi impossible : {}", e.getMessage());
        }
    }

    private String jwt(String audience) throws Exception {
        publicKey();
        String header = B64URL.encodeToString("{\"typ\":\"JWT\",\"alg\":\"ES256\"}".getBytes(StandardCharsets.UTF_8));
        long exp = Instant.now().plusSeconds(12 * 3600).getEpochSecond();
        String claims = B64URL.encodeToString(("{\"aud\":\"" + audience + "\",\"exp\":" + exp
                + ",\"sub\":\"mailto:contact@ferraille-tn.com\"}").getBytes(StandardCharsets.UTF_8));
        String unsigned = header + "." + claims;
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(privateKey);
        signer.update(unsigned.getBytes(StandardCharsets.US_ASCII));
        return unsigned + "." + B64URL.encodeToString(derToRaw(signer.sign()));
    }

    private void loadOrCreateKeys() {
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "select key, value from app_settings where key in ('vapid.public', 'vapid.private')");
            String pub = null;
            String priv = null;
            for (Map<String, Object> row : rows) {
                if ("vapid.public".equals(row.get("key"))) {
                    pub = (String) row.get("value");
                } else {
                    priv = (String) row.get("value");
                }
            }
            if (pub == null || priv == null) {
                KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
                generator.initialize(new ECGenParameterSpec("secp256r1"));
                KeyPair pair = generator.generateKeyPair();
                pub = B64URL.encodeToString(uncompressed((ECPublicKey) pair.getPublic()));
                priv = Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded());
                jdbc.update("insert into app_settings (key, value) values ('vapid.public', ?) on conflict (key) do update set value = excluded.value", pub);
                jdbc.update("insert into app_settings (key, value) values ('vapid.private', ?) on conflict (key) do update set value = excluded.value", priv);
            }
            privateKey = KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(priv)));
            publicKey = pub;
        } catch (Exception e) {
            throw new IllegalStateException("Clés VAPID indisponibles", e);
        }
    }

    static byte[] uncompressed(ECPublicKey key) {
        byte[] out = new byte[65];
        out[0] = 0x04;
        copy32(key.getW().getAffineX().toByteArray(), out, 1);
        copy32(key.getW().getAffineY().toByteArray(), out, 33);
        return out;
    }

    static byte[] derToRaw(byte[] der) {
        int offset = 3;
        if ((der[1] & 0xFF) > 0x80) {
            offset += (der[1] & 0xFF) - 0x80;
        }
        int rLength = der[offset];
        byte[] r = java.util.Arrays.copyOfRange(der, offset + 1, offset + 1 + rLength);
        int sOffset = offset + 1 + rLength + 1;
        int sLength = der[sOffset];
        byte[] s = java.util.Arrays.copyOfRange(der, sOffset + 1, sOffset + 1 + sLength);
        byte[] raw = new byte[64];
        copy32(r, raw, 0);
        copy32(s, raw, 32);
        return raw;
    }

    private static void copy32(byte[] src, byte[] dest, int at) {
        int start = Math.max(0, src.length - 32);
        int len = src.length - start;
        System.arraycopy(src, start, dest, at + 32 - len, len);
    }

    private static String cut(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }
}
