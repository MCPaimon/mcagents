package io.github.mcpaimon.mcagents.common;

import io.github.mcpaimon.mcagents.common.utils.ApiKeyResolver;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the rule that decides whose API key a request spends.
 *
 * <p>The rule is the plugin's whole billing story — a player must never spend
 * the server's key, and the console must never fail for want of one — so it is
 * asserted here rather than left to the paths that consume it.</p>
 */
class ApiKeyResolverTest {

    /**
     * A stored-key source standing in for MCAgents storage: it answers with a
     * key naming the owner that asked, so a resolution can be traced back to
     * the type and identifier it was made for.
     */
    private static final MCAgentsProvider.ApiKeySource STORED =
        (callerType, callerId) -> CompletableFuture.completedFuture("stored:" + callerType + ":" + callerId);

    /**
     * Resolves a key and waits for it, so each test reads as one assertion.
     *
     * @param resolver   The resolver under test.
     * @param callerType The caller type to resolve for.
     * @param callerId   The caller's identifier.
     * @return The resolved key.
     */
    private static String resolve(ApiKeyResolver resolver, String callerType, String callerId) {
        return resolver.resolve(callerType, callerId).join();
    }

    @Test
    @DisplayName("A player spends the key that player stored")
    void playerUsesItsOwnStoredKey() {
        ApiKeyResolver resolver = new ApiKeyResolver(STORED);
        resolver.setServerApiKey("server-key");

        assertEquals("stored:player:uuid-1", resolve(resolver, ApiKeyResolver.PLAYER, "uuid-1"));
    }

    @Test
    @DisplayName("A guild spends the key stored for the guild")
    void guildUsesItsOwnStoredKey() {
        ApiKeyResolver resolver = new ApiKeyResolver(STORED);
        resolver.setServerApiKey("server-key");

        assertEquals("stored:guild:guild-1", resolve(resolver, ApiKeyResolver.GUILD, "guild-1"));
    }

    @Test
    @DisplayName("Anything running as the server falls back to the configured server key")
    void serverUsesTheConfiguredKey() {
        ApiKeyResolver resolver = new ApiKeyResolver(STORED);
        resolver.setServerApiKey("server-key");

        assertEquals("server-key", resolve(resolver, ApiKeyResolver.SERVER, "any-id"));
        // The type is what decides, whatever case the caller wrote it in.
        assertEquals("server-key", resolve(resolver, "SERVER", "any-id"));
    }

    @Test
    @DisplayName("A configuration reload changes the server key without re-registering the type")
    void serverKeyIsReadPerRequest() {
        ApiKeyResolver resolver = new ApiKeyResolver(STORED);
        resolver.setServerApiKey("old-key");
        assertEquals("old-key", resolve(resolver, ApiKeyResolver.SERVER, "console"));

        resolver.setServerApiKey("new-key");
        assertEquals("new-key", resolve(resolver, ApiKeyResolver.SERVER, "console"));
    }

    @Test
    @DisplayName("A caller type nobody registered reads its own stored key")
    void unknownTypeFallsBackToStorage() {
        ApiKeyResolver resolver = new ApiKeyResolver(STORED);
        resolver.setServerApiKey("server-key");

        // A future kind of owner works with no change to the resolver: it just
        // has to store its key the ordinary way.
        assertEquals("stored:town:town-1", resolve(resolver, "town", "town-1"));
    }

    @Test
    @DisplayName("A registered source takes over its caller type")
    void registeredSourceOverridesTheDefault() {
        ApiKeyResolver resolver = new ApiKeyResolver(STORED);

        assertTrue(resolver.register("party", (type, id) -> CompletableFuture.completedFuture("party-key")));
        assertEquals("party-key", resolve(resolver, "party", "party-1"));

        // Replacing a built-in type is allowed, and reported as a replacement.
        assertFalse(resolver.register(ApiKeyResolver.GUILD, (type, id) -> CompletableFuture.completedFuture("guild-plugin-key")));
        assertEquals("guild-plugin-key", resolve(resolver, ApiKeyResolver.GUILD, "guild-1"));
    }

    @Test
    @DisplayName("A caller with no key resolves to blank instead of failing")
    void missingKeyResolvesToBlank() {
        ApiKeyResolver resolver = new ApiKeyResolver(STORED);

        // No server key configured at all.
        assertEquals("", resolve(resolver, ApiKeyResolver.SERVER, "console"));
    }

    @Test
    @DisplayName("A source that fails never breaks the request it was resolving for")
    void failingSourceResolvesToBlank() {
        ApiKeyResolver resolver = new ApiKeyResolver(STORED);
        resolver.register("broken", (type, id) -> CompletableFuture.failedFuture(new IllegalStateException("down")));
        resolver.register("throwing", (type, id) -> {
            throw new IllegalStateException("threw outright");
        });

        assertEquals("", resolve(resolver, "broken", "id"));
        assertEquals("", resolve(resolver, "throwing", "id"));
    }

    @Test
    @DisplayName("A caller that names no type is treated as a player")
    void blankTypeIsTreatedAsPlayer() {
        ApiKeyResolver resolver = new ApiKeyResolver(STORED);
        resolver.setServerApiKey("server-key");

        assertEquals("stored:player:uuid-1", resolve(resolver, "", "uuid-1"));
        assertEquals("stored:player:uuid-1", resolve(resolver, null, "uuid-1"));
    }

    @Test
    @DisplayName("Only the server type is recognised as running for the server")
    void onlyServerTypeIsServer() {
        assertTrue(ApiKeyResolver.isServer(ApiKeyResolver.SERVER));
        assertTrue(ApiKeyResolver.isServer("Server"));
        assertFalse(ApiKeyResolver.isServer(ApiKeyResolver.PLAYER));
        assertFalse(ApiKeyResolver.isServer(null));
    }
}
