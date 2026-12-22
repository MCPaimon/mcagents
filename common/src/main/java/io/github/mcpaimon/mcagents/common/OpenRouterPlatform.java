package io.github.mcpaimon.mcagents.common;

import io.github.mcpaimon.mcagents.api.database.AgentDatabase;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** The one AI platform data is stored under, and the models registered for it. */
public final class OpenRouterPlatform {

    /** The name its row is stored under. */
    static final String NAME = "openrouter";

    private final AgentDatabase database;
    private volatile Integer id;

    /**
     * Creates the platform.
     *
     * @param database Where its row and models are kept.
     */
    public OpenRouterPlatform(AgentDatabase database) {
        this.database = database;
    }

    /** {@return a future holding the id of the platform's row, added on first use} */
    public CompletableFuture<Integer> id() {
        Integer known = this.id;
        if (known != null) {
            return CompletableFuture.completedFuture(known);
        }
        return this.database.platformId(NAME, ProviderSettings.DEFAULT_URL).thenApply(found -> this.id = found);
    }

    /**
     * Registers a model, so accounts can choose it.
     *
     * @param model The model.
     * @return A future that completes once it is stored.
     */
    public CompletableFuture<Void> addModel(String model) {
        return id().thenCompose(platform -> this.database.addModel(platform, model));
    }

    /** {@return a future holding every registered model} */
    public CompletableFuture<List<String>> models() {
        return id().thenCompose(this.database::models);
    }
}
