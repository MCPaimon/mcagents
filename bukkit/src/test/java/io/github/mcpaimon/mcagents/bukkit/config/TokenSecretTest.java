package io.github.mcpaimon.mcagents.bukkit.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Stored keys are never encrypted with a secret everyone knows. */
class TokenSecretTest {

    @TempDir
    Path folder;

    private final StringBuilder logged = new StringBuilder();
    private final Logger logger = Logger.getAnonymousLogger();

    @Test
    void aSecretOfTheOwnerIsUsedAsWritten() {
        assertEquals("my own", TokenSecret.resolve("my own", this.folder, this.logger));
        assertFalse(Files.exists(this.folder.resolve("secret.key")));
    }

    @Test
    void aBlankOrPublicSecretIsReplacedByOneRandomSecret() {
        this.logger.addHandler(new Handler() {
            @Override public void publish(LogRecord message) { TokenSecretTest.this.logged.append(message.getMessage()); }
            @Override public void flush() { }
            @Override public void close() { }
        });

        String generated = TokenSecret.resolve("secretkey", this.folder, this.logger);

        assertTrue(generated.length() >= 40, "too short");
        assertTrue(this.logged.toString().contains("secret.key"));
        assertFalse(this.logged.toString().contains(generated));
        assertEquals(generated, TokenSecret.resolve(null, this.folder, this.logger));
        assertEquals(generated, TokenSecret.resolve(" ", this.folder, this.logger));
        assertNotEquals(generated, TokenSecret.resolve("", this.folder.resolve("other"), this.logger));
    }
}
