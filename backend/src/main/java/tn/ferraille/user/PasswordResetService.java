package tn.ferraille.user;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.ferraille.common.ApiException;
import tn.ferraille.mail.EmailService;
import tn.ferraille.security.JwtService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Réinitialisation du mot de passe par un lien envoyé par email, valable une heure et utilisable une seule fois.
 */
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    /**
     * Nombre maximal de liens envoyés à un même compte en une heure.
     */
    static final int MAX_PER_HOUR = 3;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbc;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailService emailService;

    /**
     * Envoie un lien de réinitialisation si un compte correspond à l'adresse. Ne dit jamais si le compte existe.
     *
     * @param email adresse saisie
     */
    @Transactional
    public void request(String email) {
        String mail = email == null ? "" : email.trim().toLowerCase();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select id from users
                where role <> 'ADMIN' and (lower(email) = ? or ((email is null or email = '') and lower(notify_email) = ?))
                order by (lower(email) = ?) desc nulls last, id limit 1""", mail, mail, mail);
        if (rows.isEmpty()) {
            return;
        }
        Long userId = ((Number) rows.get(0).get("id")).longValue();
        Integer recent = jdbc.queryForObject(
                "select count(*) from password_resets where user_id = ? and created_at > now() - interval '1 hour'", Integer.class, userId);
        if (recent != null && recent >= MAX_PER_HOUR) {
            return;
        }
        String token = newToken();
        jdbc.update("insert into password_resets (token_hash, user_id, expires_at) values (?, ?, now() + interval '1 hour')",
                hash(token), userId);
        emailService.sendPasswordReset(userId, token);
    }

    /**
     * Change le mot de passe avec un lien encore valable et connecte l'utilisateur.
     *
     * @param token    jeton reçu dans le lien
     * @param password nouveau mot de passe
     * @return la session de l'utilisateur
     */
    @Transactional
    public AuthDtos.AuthResponse reset(String token, String password) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select user_id from password_resets where token_hash = ? and used_at is null and expires_at > now() for update",
                hash(token == null ? "" : token.trim()));
        if (rows.isEmpty()) {
            throw ApiException.badRequest("Ce lien a expiré ou a déjà servi. Demande un nouveau lien.");
        }
        Long userId = ((Number) rows.get(0).get("user_id")).longValue();
        User user = userRepository.findById(userId).orElseThrow(() -> ApiException.badRequest("Compte introuvable"));
        user.setPasswordHash(passwordEncoder.encode(password));
        if (user.getEmail() == null || user.getEmail().isBlank()) {
            String notify = jdbc.queryForObject("select notify_email from users where id = ?", String.class, userId);
            if (notify != null && !notify.isBlank() && !userRepository.existsByEmailIgnoreCase(notify.trim())) {
                user.setEmail(notify.trim().toLowerCase());
            }
        }
        userRepository.save(user);
        jdbc.update("update password_resets set used_at = now() where user_id = ? and used_at is null", userId);
        return new AuthDtos.AuthResponse(jwtService.generate(user), AuthDtos.UserResponse.from(user));
    }

    static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
