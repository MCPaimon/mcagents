package io.github.mcpaimon.mcagents.bukkit.storage;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Logger;

/** The tool categories in {@code categories.json}. */
public final class CategoryFile {

    private final JsonMapFile file;

    /**
     * Points at the file.
     *
     * @param dataFolder The plugin folder.
     * @param logger     Where problems are reported.
     */
    public CategoryFile(Path dataFolder, Logger logger) {
        this.file = new JsonMapFile(dataFolder.resolve("categories.json"), logger);
    }

    /** {@return the descriptions by category id; the file is written with defaults when missing} */
    public Map<String, String> load() {
        JsonObject defaults = new JsonObject();
        defaults.addProperty("account_management", "Tools for managing user API tokens and accounts.");
        defaults.addProperty("system_management", "Tools for managing the AI plugin system, platforms, and models.");
        defaults.addProperty("admin", "Administrative tools that require operator (OP) permissions.");
        defaults.addProperty("time", "Tools related to checking the current time and date.");
        defaults.addProperty("climate", "Tools related to checking the weather and climate conditions.");
        Map<String, String> categories = new LinkedHashMap<>();
        this.file.load(defaults).orElseGet(JsonObject::new).asMap().forEach((id, description) -> categories.put(id,
                description.isJsonPrimitive() ? description.getAsString() : ""));
        return categories;
    }

    /**
     * Adds a category to the file.
     *
     * @param id          The category id.
     * @param description When the AI should pick it.
     */
    public void save(String id, String description) {
        this.file.put(id, new JsonPrimitive(description));
    }
}
