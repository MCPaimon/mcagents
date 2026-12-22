package io.github.mcpaimon.mcagents.common.tool;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.logging.Logger;

/**
 * The tool categories in memory. A category is an id and the description the AI
 * picks it by: the model chooses categories first, and only the tools in them
 * are considered afterwards.
 */
public final class CategoryRegistry {

    private final Map<String, String> categories = new ConcurrentHashMap<>();
    private final Logger logger;
    private final BiConsumer<String, String> save;

    /**
     * Creates an empty registry.
     *
     * @param logger Where a skipped duplicate is reported.
     * @param save   Keeps a newly registered category: its id and description.
     */
    public CategoryRegistry(Logger logger, BiConsumer<String, String> save) {
        this.logger = logger;
        this.save = save;
    }

    /**
     * Adds a category that is already kept somewhere. A taken id is left as it is.
     *
     * @param id          The category id.
     * @param description When the AI should pick it.
     */
    public void load(String id, String description) {
        this.categories.putIfAbsent(id, description);
    }

    /**
     * Adds a new category and keeps it. A taken id is left as it is.
     *
     * @param id          The category id.
     * @param description When the AI should pick it.
     */
    public void register(String id, String description) {
        if (id == null || id.isBlank()) {
            return;
        }
        if (this.categories.putIfAbsent(id, description) != null) {
            this.logger.info("Category '" + id + "' already exists; registration skipped.");
            return;
        }
        this.save.accept(id, description);
    }

    /** {@return a snapshot of the descriptions by id} */
    public Map<String, String> all() {
        return new HashMap<>(this.categories);
    }
}
