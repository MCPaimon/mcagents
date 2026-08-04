package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * The in-memory registry of tool categories.
 *
 * <p>A category is an id and the description the AI picks it by. They are the
 * first stage of the tool funnel: the model chooses categories, and only the
 * tools in them are considered afterwards.</p>
 *
 * <p><strong>Internal.</strong> This package sits behind
 * {@link io.github.mcpaimon.mcagents.common.MCAgentsProvider}: it is public only
 * because the provider lives in the parent package, and no module outside
 * {@code common} may name it. That boundary is enforced by
 * {@code ArchitectureBoundaryTest}, the same way the storage backends and the
 * workflow client are kept out of reach.</p>
 */
public final class CategoryRegistry {

    /**
     * A thread-safe map storing registered categories and their descriptions.
     */
    private final Map<String, String> categories = new ConcurrentHashMap<>();

    /**
     * The plugin logger, used to report a skipped duplicate.
     */
    private final Logger logger;

    /**
     * Where a newly registered category is written back to, when the platform
     * layer supplied a store. Null means memory only.
     */
    private volatile MCAgentsProvider.StorageBackend storageBackend;

    /**
     * Builds an empty registry.
     *
     * @param logger The plugin logger used to report a skipped duplicate.
     */
    public CategoryRegistry(Logger logger) {
        this.logger = logger;
    }

    /**
     * Sets the store newly registered categories are persisted to.
     *
     * @param storageBackend The backend implementation, or {@code null} to disable persistence.
     */
    public void setStorageBackend(MCAgentsProvider.StorageBackend storageBackend) {
        this.storageBackend = storageBackend;
    }

    /**
     * Adds a category in memory only, leaving an existing id untouched.
     *
     * @param categoryId  The unique identifier of the category.
     * @param description A brief description of the category.
     */
    public void create(String categoryId, String description) {
        if (this.categories.containsKey(categoryId)) {
            this.logger.info("Category '" + categoryId + "' is already registered.");
            return;
        }
        this.categories.put(categoryId, description);
    }

    /**
     * Adds a category and persists it, leaving an existing id untouched.
     *
     * @param categoryId  The unique identifier of the category.
     * @param description A brief description of the category.
     * @return {@code true} if the category was newly added, {@code false} if it already existed.
     */
    public boolean register(String categoryId, String description) {
        if (categoryId == null || categoryId.isBlank()) {
            return false;
        }
        if (this.categories.putIfAbsent(categoryId, description) != null) {
            this.logger.info("Category '" + categoryId + "' already exists; registration skipped.");
            return false;
        }
        MCAgentsProvider.StorageBackend backend = this.storageBackend;
        if (backend != null) {
            backend.persistCategory(categoryId, description);
        }
        return true;
    }

    /**
     * Reads every registered category.
     *
     * @return A copy of the ids and their descriptions.
     */
    public Map<String, String> all() {
        return new HashMap<>(this.categories);
    }
}
