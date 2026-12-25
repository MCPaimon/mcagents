package io.github.mcpaimon.mcagents.common.account;

import io.github.mcengine.mclibs.api.agent.ToolCaller;

import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * Decides whose API key a request spends: the server spends the configured one,
 * and every other account the key stored for it. Being an operator changes
 * nothing.
 */
public final class ApiKeyResolver {

    private final String serverKey;
    private final Function<ToolCaller, CompletableFuture<String>> storedKeys;

    /**
     * Creates the resolver.
     *
     * @param serverKey  The key the server spends, blank when none is configured.
     * @param storedKeys Reads the key an account stored.
     */
    public ApiKeyResolver(String serverKey, Function<ToolCaller, CompletableFuture<String>> storedKeys) {
        this.serverKey = serverKey;
        this.storedKeys = storedKeys;
    }

    /**
     * Finds the key a caller spends.
     *
     * @param caller The caller.
     * @return A future holding the key, blank when there is none. It fails when
     *         the storage cannot be read, so nobody is told to store a key again.
     */
    public CompletableFuture<String> resolve(ToolCaller caller) {
        if (caller.isServer()) {
            return CompletableFuture.completedFuture(this.serverKey);
        }
        return this.storedKeys.apply(caller);
    }

    /**
     * Tells whether a caller has a key to spend, without showing it.
     *
     * @param caller The caller.
     * @return A future holding false when there is none. It fails when the storage
     *         cannot be read.
     */
    public CompletableFuture<Boolean> hasKey(ToolCaller caller) {
        return resolve(caller).thenApply(key -> !key.isBlank());
    }
}
