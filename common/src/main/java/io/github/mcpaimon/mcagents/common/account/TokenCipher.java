package io.github.mcpaimon.mcagents.common.account;

import io.github.mcengine.mclibs.api.account.Account;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.logging.Logger;

/**
 * Encrypts API keys with AES-256-GCM before they reach the database.
 *
 * <p>Each value is bound to the account and platform of its row, so a value
 * that was changed or copied to another account does not decrypt.</p>
 */
public final class TokenCipher {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int KEY_BYTES = 32;
    private static final int ROUNDS = 600_000;
    /** The same on every server, because servers that share a database share only the secret. */
    private static final byte[] SALT = "mcagents:token.secret".getBytes(StandardCharsets.UTF_8);

    private final SecretKeySpec secretKey;
    private final SecureRandom random = new SecureRandom();
    private final Logger logger;

    /**
     * Derives the key, which takes a moment, so create one cipher and keep it.
     *
     * @param secret The secret API keys are encrypted with.
     * @param logger Where a stored value that does not decrypt is reported.
     * @throws IllegalArgumentException When the secret is blank.
     */
    public TokenCipher(String secret, Logger logger) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("A secret is needed to encrypt API keys.");
        }
        this.secretKey = new SecretKeySpec(key(secret.trim()), "AES");
        this.logger = logger;
    }

    /** Uses 32 random bytes as they are, and makes anything a person thought of slow to guess. */
    private static byte[] key(String secret) {
        try {
            byte[] decoded = Base64.getDecoder().decode(secret);
            if (decoded.length == KEY_BYTES) {
                return decoded;
            }
        } catch (IllegalArgumentException ignored) {
            // Not Base64, so it is a text.
        }
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(new PBEKeySpec(secret.toCharArray(), SALT, ROUNDS, KEY_BYTES * Byte.SIZE)).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("The key for token.secret could not be derived.", e);
        }
    }

    /**
     * Encrypts an API key.
     *
     * @param key        The API key.
     * @param account    The account it belongs to.
     * @param platformId The platform it is for.
     * @return The nonce and the encrypted key in Base64, or a blank key as it is.
     * @throws IllegalStateException When it cannot be encrypted, so it is never stored in plain text.
     */
    public String encrypt(String key, Account account, int platformId) {
        if (key == null || key.isBlank()) {
            return "";
        }
        byte[] nonce = new byte[NONCE_BYTES];
        this.random.nextBytes(nonce);
        try {
            byte[] encrypted = cipher(Cipher.ENCRYPT_MODE, nonce, account, platformId)
                    .doFinal(key.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(NONCE_BYTES + encrypted.length).put(nonce).put(encrypted).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("The API key could not be encrypted, so it was not saved.", e);
        }
    }

    /**
     * Decrypts what {@link #encrypt} returned for the same account and platform.
     *
     * @param stored     The stored value.
     * @param account    The account of its row.
     * @param platformId The platform of its row.
     * @return The API key, blank when the value was changed, belongs to another account or was stored
     *         under another secret.
     */
    public String decrypt(String stored, Account account, int platformId) {
        if (stored == null || stored.isBlank()) {
            return "";
        }
        try {
            ByteBuffer value = ByteBuffer.wrap(Base64.getDecoder().decode(stored));
            byte[] nonce = new byte[Math.min(NONCE_BYTES, value.remaining())];
            value.get(nonce);
            byte[] encrypted = new byte[value.remaining()];
            value.get(encrypted);
            return new String(cipher(Cipher.DECRYPT_MODE, nonce, account, platformId).doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            this.logger.warning("The stored API key of " + account.type() + " " + account.uuid() + " cannot be decrypted: "
                    + "token.secret changed, or the row was changed by hand. Its owner has to set it again.");
            return "";
        }
    }

    private Cipher cipher(int mode, byte[] nonce, Account account, int platformId) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(mode, this.secretKey, new GCMParameterSpec(TAG_BITS, nonce));
        cipher.updateAAD((account.type() + "|" + account.uuid() + "|" + platformId).getBytes(StandardCharsets.UTF_8));
        return cipher;
    }
}
