package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.database.IAIDatabase;
import io.github.mcpaimon.mcagents.api.model.AIModel;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * The OpenRouter models the server offers, kept in storage under the one
 * platform every model hangs off.
 *
 * <p><strong>Internal.</strong> This package sits behind
 * {@link io.github.mcpaimon.mcagents.common.MCAgentsProvider}: it is public only
 * because the provider lives in the parent package, and no module outside
 * {@code common} may name it. That boundary is enforced by
 * {@code ArchitectureBoundaryTest}, the same way the storage backends and the
 * workflow client are kept out of reach.</p>
 */
public final class ModelCatalog {

    /**
     * The storage backend the models live in.
     */
    private final IAIDatabase database;

    /**
     * The resolver of the platform every model hangs off.
     */
    private final PlatformResolver platforms;

    /**
     * Builds the catalog.
     *
     * @param database  The storage backend the models live in.
     * @param platforms The resolver of the platform every model hangs off.
     */
    public ModelCatalog(IAIDatabase database, PlatformResolver platforms) {
        this.database = database;
        this.platforms = platforms;
    }

    /**
     * Registers a model under OpenRouter.
     *
     * @param modelId The OpenRouter model identifier.
     * @return A future completing with the stored model.
     */
    public CompletableFuture<AIModel> register(String modelId) {
        return this.platforms.openRouter().thenCompose(platform -> this.database.createModel(platform.id(), modelId));
    }

    /**
     * Lists every model registered under OpenRouter.
     *
     * @return A future completing with the models.
     */
    public CompletableFuture<List<AIModel>> all() {
        return this.platforms.openRouter().thenCompose(platform -> this.database.getModelsByPlatform(platform.id()));
    }
}
