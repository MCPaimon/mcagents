package io.github.mcpaimon.mcagents.common.account;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.logging.Logger;

/**
 * The AES cipher that protects stored API tokens.
 *
 * <p>A token reaches a storage backend already encrypted and is decrypted again
 * on the way out, so no backend ever sees one in plain text. Gathering that in
 * one place keeps the key derivation, the IV handling, and the failure
 * behaviour in a single readable unit instead of spread through the provider's
 * account methods.</p>
 *
 * <p><strong>Internal.</strong> This package sits behind
 * {@link io.github.mcpaimon.mcagents.common.MCAgentsProvider}: it is public only
 * because the provider lives in the parent package, and no module outside
 * {@code common} may name it. That boundary is enforced by
 * {@code ArchitectureBoundaryTest}, the same way the storage backends and the
 * workflow client are kept out of reach.</p>
 */
public final class TokenCipher {

    /**
     * The cipher transformation every token is encrypted with.
     */
    private static final String TRANSFORMATION = "AES/CBC/PKCS5Padding";

    /**
     * The initialization vector length, in bytes; also the prefix length of an
     * encrypted value, since the IV is stored in front of the ciphertext.
     */
    private static final int IV_LENGTH = 16;

    /**
     * The key used when a server never configured {@code token.secret}. It
     * keeps the plugin working, and its name says why it must not stay.
     */
    private static final String FALLBACK_SECRET = "default_fallback_secret_do_not_use_in_prod";

    /**
     * The AES key derived from the configured secret.
     */
    private final SecretKeySpec secretKey;

    /**
     * The source of a fresh initialization vector for every encryption.
     */
    private final SecureRandom secureRandom;

    /**
     * The plugin logger, used to report an encryption failure without
     * interrupting the operation that triggered it.
     */
    private final Logger logger;

    /**
     * Builds a cipher around the configured secret.
     *
     * @param secret The secret string tokens are encrypted with; blank falls back to a fixed key.
     * @param logger The plugin logger used to report an encryption failure.
     */
    public TokenCipher(String secret, Logger logger) {
        this.secretKey = generateEncryptionKey(secret);
        this.secureRandom = new SecureRandom();
        this.logger = logger;
    }

    /**
     * Derives a 256-bit AES key from a secret string by hashing it with SHA-256.
     *
     * @param secret The secret string to generate the key from.
     * @return The generated key specification.
     */
    private static SecretKeySpec generateEncryptionKey(String secret) {
        try {
            String effective = (secret == null || secret.isBlank()) ? FALLBACK_SECRET : secret;
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] key = sha.digest(effective.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(key, "AES");
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate encryption key", e);
        }
    }

    /**
     * Encrypts a token with a fresh random IV, returning the IV and the
     * ciphertext together as one Base64 string.
     *
     * <p>A failure is logged and the input returned unchanged, so a broken
     * cipher never costs a player their token mid-operation.</p>
     *
     * @param strToEncrypt The plain text token to encrypt.
     * @return The Base64 encoded IV and ciphertext, or the input when it is null or blank.
     */
    public String encrypt(String strToEncrypt) {
        if (strToEncrypt == null || strToEncrypt.isBlank()) return strToEncrypt;
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            byte[] iv = new byte[IV_LENGTH];
            secureRandom.nextBytes(iv);
            IvParameterSpec ivParameterSpec = new IvParameterSpec(iv);

            cipher.init(Cipher.ENCRYPT_MODE, secretKey, ivParameterSpec);
            byte[] encrypted = cipher.doFinal(strToEncrypt.getBytes(StandardCharsets.UTF_8));

            // Combine IV and encrypted data
            byte[] combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);

            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            this.logger.warning("Error while encrypting token: " + e.getMessage());
            return strToEncrypt;
        }
    }

    /**
     * Decrypts a value produced by {@link #encrypt(String)}, reading the IV from
     * its first {@value #IV_LENGTH} bytes.
     *
     * <p>Anything that does not decrypt is returned unchanged, which is what
     * lets a token stored before encryption existed still be read back.</p>
     *
     * @param strToDecrypt The encrypted Base64 string.
     * @return The plain text token, or the input when it cannot be decrypted.
     */
    public String decrypt(String strToDecrypt) {
        if (strToDecrypt == null || strToDecrypt.isBlank()) return strToDecrypt;
        try {
            byte[] decoded = Base64.getDecoder().decode(strToDecrypt);

            if (decoded.length < IV_LENGTH) {
                return strToDecrypt; // Not long enough to contain an IV, likely a plaintext fallback
            }

            byte[] iv = new byte[IV_LENGTH];
            System.arraycopy(decoded, 0, iv, 0, IV_LENGTH);
            IvParameterSpec ivParameterSpec = new IvParameterSpec(iv);

            byte[] encrypted = new byte[decoded.length - IV_LENGTH];
            System.arraycopy(decoded, IV_LENGTH, encrypted, 0, encrypted.length);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, ivParameterSpec);

            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception e) {
            // Failsafe: return original string if decryption fails (e.g., legacy plain text token)
            return strToDecrypt;
        }
    }
}
