package io.github.mcpaimon.mcagents.common.account;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.api.database.AiPlatform;

import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;

/**
 * Decides whose API key a request spends: every account spends the key stored for
 * it, except that the server spends the configured one on OpenRouter. Being an
 * operator changes nothing.
 */
public final class ApiKeyResolver {

    private final String serverKey;
    private final BiFunction<ToolCaller, AiPlatform, CompletableFuture<String>> storedKeys;

    /**
     * Creates the resolver.
     *
     * @param serverKey  The key the server spends on OpenRouter, blank when none is configured.
     * @param storedKeys Reads the key an account stored for a provider.
     */
    public ApiKeyResolver(String serverKey, BiFunction<ToolCaller, AiPlatform, CompletableFuture<String>> storedKeys) {
        this.serverKey = serverKey;
        this.storedKeys = storedKeys;
    }

    /**
     * Finds the key a caller spends.
     *
     * @param caller   The caller.
     * @param platform The provider that answers.
     * @return A future holding the key, blank when there is none. It fails when
     *         the storage cannot be read, so nobody is told to store a key again.
     */
    public CompletableFuture<String> resolve(ToolCaller caller, AiPlatform platform) {
        if (caller.isServer() && platform.isOpenRouter()) {
            return CompletableFuture.completedFuture(this.serverKey);
        }
        return this.storedKeys.apply(caller, platform);
    }

    /**
     * Tells whether a caller has a key to spend, without showing it.
     *
     * @param caller   The caller.
     * @param platform The provider.
     * @return A future holding false when there is none. It fails when the storage
     *         cannot be read.
     */
    public CompletableFuture<Boolean> hasKey(ToolCaller caller, AiPlatform platform) {
        return resolve(caller, platform).thenApply(key -> !key.isBlank());
    }
}
