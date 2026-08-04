package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.database.IAIDatabase;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Resolves the single AI platform MCAgents talks to, and remembers it.
 *
 * <p>OpenRouter is the only supported provider, so every account, session,
 * model, and log hangs off one stored row. Finding that row is a
 * lookup-or-create against the database, and the answer never changes while the
 * server runs — so it is resolved once and cached rather than queried on every
 * prompt.</p>
 *
 * <p><strong>Internal.</strong> This package sits behind
 * {@link io.github.mcpaimon.mcagents.common.MCAgentsProvider}: it is public only
 * because the provider lives in the parent package, and no module outside
 * {@code common} may name it. That boundary is enforced by
 * {@code ArchitectureBoundaryTest}, the same way the storage backends and the
 * workflow client are kept out of reach.</p>
 */
public final class PlatformResolver {

    /**
     * The display name the single supported AI platform is stored under.
     */
    public static final String OPENROUTER_NAME = "openrouter";

    /**
     * The base URL of the OpenRouter API, the only endpoint MCAgents calls.
     */
    public static final String OPENROUTER_URL = "https://openrouter.ai/api/v1";

    /**
     * The store the platform row is read from and, on first run, written to.
     */
    private final IAIDatabase database;

    /**
     * The resolved row, once it is known. Volatile because workflow callbacks
     * resolve it from several threads.
     */
    private volatile AIPlatform openRouterPlatform;

    /**
     * Builds a resolver over one storage backend.
     *
     * @param database The store the platform row lives in.
     */
    public PlatformResolver(IAIDatabase database) {
        this.database = database;
    }

    /**
     * Resolves the OpenRouter platform, registering it on first use.
     *
     * <p>A second caller arriving before the first has finished may repeat the
     * lookup; both then see the same stored row, so the race costs one extra
     * query and nothing else.</p>
     *
     * @return A future completing with the stored OpenRouter platform.
     */
    public CompletableFuture<AIPlatform> openRouter() {
        AIPlatform cached = this.openRouterPlatform;
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }
        return this.database.getAllPlatforms().thenCompose(platforms -> {
            Optional<AIPlatform> existing = platforms.stream()
                    .filter(p -> OPENROUTER_NAME.equalsIgnoreCase(p.displayName()))
                    .findFirst();
            if (existing.isPresent()) {
                this.openRouterPlatform = existing.get();
                return CompletableFuture.completedFuture(existing.get());
            }
            return this.database.createPlatform(OPENROUTER_NAME, OPENROUTER_URL).thenApply(created -> {
                this.openRouterPlatform = created;
                return created;
            });
        });
    }
}
