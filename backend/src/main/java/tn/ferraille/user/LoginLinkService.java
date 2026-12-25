package tn.ferraille.user;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.ferraille.common.ApiException;
import tn.ferraille.security.JwtService;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Liens de connexion en un toucher, envoyés par WhatsApp ou par email : ils ouvrent une page du site en connectant le
 * vendeur, sans mot de passe. Un lien reste valable 14 jours.
 */
@Service
public class LoginLinkService {

    /**
     * Durée de validité d'un lien, en jours.
     */
    static final int DAYS = 14;

    private final JdbcTemplate jdbc;
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final String publicUrl;

    public LoginLinkService(JdbcTemplate jdbc, UserRepository userRepository, JwtService jwtService,
                            @Value("${ferraille.public-url:}") String publicUrl) {
        this.jdbc = jdbc;
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.publicUrl = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
    }

    /**
     * Crée un lien qui connecte l'utilisateur et ouvre une page du site. Les comptes administrateurs et supprimés
     * reçoivent un lien simple, sans connexion.
     *
     * @param userId utilisateur à connecter
     * @param path   page à ouvrir, par exemple /mes-annonces
     * @return le lien absolu
     */
    @Transactional
    public String link(Long userId, String path) {
        String target = safePath(path);
        List<String> roles = jdbc.queryForList(
                "select role from users where id = ? and full_name <> 'Compte supprimé'", String.class, userId);
        if (roles.isEmpty() || "ADMIN".equals(roles.get(0))) {
            return publicUrl + target;
        }
        jdbc.update("delete from login_links where user_id = ? and expires_at < now()", userId);
        String token = PasswordResetService.newToken();
        jdbc.update("insert into login_links (token_hash, user_id, expires_at) values (?, ?, now() + make_interval(days => ?))",
                PasswordResetService.hash(token), userId, DAYS);
        return publicUrl + "/c/" + token + "?r=" + URLEncoder.encode(target, StandardCharsets.UTF_8);
    }

    /**
     * Connecte l'utilisateur d'un lien encore valable.
     *
     * @param token jeton du lien
     * @return la session de l'utilisateur
     */
    @Transactional
    public AuthDtos.AuthResponse login(String token) {
        List<Long> ids = jdbc.queryForList(
                "select user_id from login_links where token_hash = ? and expires_at > now()", Long.class,
                PasswordResetService.hash(token == null ? "" : token.trim()));
        if (ids.isEmpty()) {
            throw ApiException.badRequest("Ce lien a expiré. Connecte-toi ou demande un nouveau lien.");
        }
        User user = userRepository.findById(ids.get(0))
                .filter(u -> u.getRole() != Role.ADMIN && !"Compte supprimé".equals(u.getFullName()))
                .orElseThrow(() -> ApiException.badRequest("Compte introuvable"));
        jdbc.update("update login_links set last_used_at = now() where token_hash = ?", PasswordResetService.hash(token.trim()));
        return new AuthDtos.AuthResponse(jwtService.generate(user), AuthDtos.UserResponse.from(user));
    }

    /**
     * @param path page demandée
     * @return la page si c'est un chemin interne du site, sinon /mes-annonces
     */
    static String safePath(String path) {
        if (path == null || !path.startsWith("/") || path.startsWith("//") || path.contains("\\") || path.length() > 300) {
            return "/mes-annonces";
        }
        return path;
    }
}
