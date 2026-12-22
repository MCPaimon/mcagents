package io.github.mcpaimon.mcagents.bukkit.config;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.logging.Logger;

/** Finds the secret that stored API keys are encrypted with. */
public final class TokenSecret {

    /** The value older versions shipped in {@code config.yml}, so everyone knows it. */
    private static final String PUBLIC_DEFAULT = "secretkey";
    private static final String FILE = "secret.key";
    private static final int BYTES = 32;

    private TokenSecret() {
    }

    /**
     * Gets the secret the owner configured. When there is none, or it is the old
     * public default, a random one is generated once and kept in {@code secret.key}.
     *
     * @param configured The {@code token.secret} in {@code config.yml}; may be null.
     * @param folder     The plugin folder.
     * @param logger     Where a new secret is announced, never its value.
     * @return The secret.
     * @throws UncheckedIOException When the file cannot be read or written.
     */
    public static String resolve(String configured, Path folder, Logger logger) {
        if (configured != null && !configured.isBlank() && !configured.equals(PUBLIC_DEFAULT)) {
            return configured;
        }
        Path file = folder.resolve(FILE);
        try {
            String kept = Files.exists(file) ? Files.readString(file).trim() : "";
            return kept.isEmpty() ? generate(file, logger) : kept;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read or write " + file + ": " + e.getMessage(), e);
        }
    }

    private static String generate(Path file, Logger logger) throws IOException {
        byte[] random = new byte[BYTES];
        new SecureRandom().nextBytes(random);
        String secret = Base64.getEncoder().encodeToString(random);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "");
        // Only the user the server runs as may read it, where the file system can say so.
        File handle = file.toFile();
        handle.setReadable(false, false);
        handle.setReadable(true, true);
        Files.writeString(file, secret);
        logger.warning("No 'token.secret' of your own is set in config.yml, so a random one was saved to " + file
                + ". It decrypts every stored API key: back it up and keep it private. API keys stored before now"
                + " cannot be read; their owners have to run '/agents token set <key>' again."
                + " Servers that share one database need the same 'token.secret'.");
        return secret;
    }
}
