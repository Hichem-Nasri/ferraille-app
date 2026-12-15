package tn.ferraille.mail;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * Signe les liens de désinscription des emails pour qu'on ne puisse pas désinscrire quelqu'un d'autre.
 */
public final class UnsubscribeSigner {

    private final byte[] secret;

    /**
     * @param secret clé secrète du serveur
     */
    public UnsubscribeSigner(String secret) {
        this.secret = (secret == null ? "" : secret).getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Calcule la signature d'un utilisateur.
     *
     * @param userId identifiant de l'utilisateur
     * @return signature courte en base64 URL
     */
    public String sign(Long userId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] full = mac.doFinal(("desabonnement:" + userId).getBytes(StandardCharsets.UTF_8));
            byte[] shortSig = java.util.Arrays.copyOf(full, 16);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(shortSig);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Vérifie une signature reçue dans un lien.
     *
     * @param userId    identifiant de l'utilisateur
     * @param signature signature du lien
     * @return vrai si la signature correspond
     */
    public boolean verify(Long userId, String signature) {
        if (userId == null || signature == null) {
            return false;
        }
        return MessageDigest.isEqual(sign(userId).getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8));
    }
}
