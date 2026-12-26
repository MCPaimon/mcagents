package io.github.mcpaimon.mcagents.bukkit.config;

import io.github.mcengine.mclibs.bukkit.settings.PluginSettings;

import java.security.SecureRandom;
import java.util.Base64;

/** Finds the secret that stored API keys are encrypted with. */
public final class TokenSecret {

    private static final String SETTING = "token.secret";
    private static final int BYTES = 32;

    private TokenSecret() {
    }

    /**
     * Gets the secret the owner set. When there is none, a random one is made once and saved with the
     * settings, so every server that shares them can read the keys.
     *
     * @param configured The setting; may be null.
     * @param settings   Where a new secret is saved, encrypted.
     * @return The secret.
     */
    public static String resolve(String configured, PluginSettings settings) {
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        byte[] random = new byte[BYTES];
        new SecureRandom().nextBytes(random);
        String secret = Base64.getEncoder().encodeToString(random);
        settings.set(SETTING, secret);
        return secret;
    }
}
