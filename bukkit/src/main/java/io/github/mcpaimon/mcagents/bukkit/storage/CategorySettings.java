package io.github.mcpaimon.mcagents.bukkit.storage;

import org.bukkit.configuration.ConfigurationSection;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.logging.Logger;

/** The tool categories in the settings, below {@code categories}. */
public final class CategorySettings {

    private static final String BLOCK = "categories";

    private final ConfigurationSection settings;
    private final BiConsumer<String, Object> save;
    private final Logger logger;

    /**
     * Points at the settings.
     *
     * @param settings The settings of MCAgents.
     * @param save     Changes a setting: its path and value.
     * @param logger   Where a category that cannot be saved is reported.
     */
    public CategorySettings(ConfigurationSection settings, BiConsumer<String, Object> save, Logger logger) {
        this.settings = settings;
        this.save = save;
        this.logger = logger;
    }

    /** {@return the descriptions by category id} */
    public Map<String, String> load() {
        Map<String, String> categories = new LinkedHashMap<>();
        ConfigurationSection block = this.settings.getConfigurationSection(BLOCK);
        if (block != null) {
            block.getKeys(false).forEach(id -> categories.put(id, block.getString(id, "")));
        }
        return categories;
    }

    /**
     * Saves a category, so its description can be changed. One that cannot be saved still counts until the server stops.
     *
     * @param id          The category id.
     * @param description When the AI should pick it.
     */
    public void save(String id, String description) {
        try {
            this.save.accept(BLOCK + '.' + id, description);
        } catch (IllegalArgumentException e) {
            this.logger.warning("The category '" + id + "' was not saved: " + e.getMessage());
        }
    }
}
