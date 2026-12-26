package io.github.mcpaimon.mcagents.bukkit.config;

import io.github.mcengine.mclibs.bukkit.settings.PluginSettings;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** Stored keys are never encrypted with a secret everyone knows. */
class TokenSecretTest {

    private final PluginSettings settings = mock(PluginSettings.class);

    @Test
    void aSecretOfTheOwnerIsUsedAsWritten() {
        assertEquals("my own", TokenSecret.resolve("my own", this.settings));
        verifyNoInteractions(this.settings);
    }

    @Test
    void aBlankSecretIsReplacedByARandomOneThatIsSaved() {
        String generated = TokenSecret.resolve(" ", this.settings);
        assertTrue(generated.length() >= 40, "too short");
        verify(this.settings).set("token.secret", generated);
        assertNotEquals(generated, TokenSecret.resolve(null, this.settings));
    }
}
