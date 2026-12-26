package io.github.mcpaimon.mcagents.common.account;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.api.database.AiPlatform;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Whose key a request spends: every caller type but the server has a key of its own. */
class ApiKeyResolverTest {

    private static final AiPlatform OPENROUTER = new AiPlatform(1, "openrouter", "https://openrouter.ai/api/v1");
    private static final AiPlatform OTHER = new AiPlatform(2, "openai", "https://api.openai.com/v1");

    private final ApiKeyResolver resolver = new ApiKeyResolver("server-key",
            (caller, platform) -> CompletableFuture.completedFuture("stored:" + caller.accountType() + ":" + caller.accountUuid()));

    private String resolve(String type, String id) {
        return this.resolver.resolve(new ToolCaller(type, id), OPENROUTER).join();
    }

    @Test
    @DisplayName("A player spends the key that player stored")
    void playerUsesItsOwnStoredKey() {
        assertEquals("stored:player:uuid-1", resolve("player", "uuid-1"));
    }

    @Test
    @DisplayName("Any other account type spends the key stored for that account")
    void otherAccountsUseTheirOwnStoredKey() {
        assertEquals("stored:guild:guild-1", resolve("guild", "guild-1"));
        assertEquals("stored:town:town-1", resolve("town", "town-1"));
    }

    @Test
    @DisplayName("Anything running as the server falls back to the configured server key")
    void serverUsesTheConfiguredKey() {
        assertEquals("server-key", this.resolver.resolve(ToolCaller.SERVER, OPENROUTER).join());
        // The type is what decides, whatever case the caller wrote it in.
        assertEquals("server-key", resolve("SERVER", "any-id"));
        assertEquals("stored:server:" + ToolCaller.SERVER.accountUuid(), this.resolver.resolve(ToolCaller.SERVER, OTHER).join(),
                "the key of OpenRouter never goes to another provider");
    }

    @Test
    @DisplayName("A store that fails is not mistaken for an account without a key")
    void failingStoreFails() {
        ApiKeyResolver down = new ApiKeyResolver("server-key",
                (caller, platform) -> CompletableFuture.failedFuture(new IllegalStateException("down")));
        assertThrows(CompletionException.class, () -> down.resolve(new ToolCaller("player", "id"), OPENROUTER).join());
    }
}
