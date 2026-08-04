package io.github.mcpaimon.mcagents.bukkit.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.PromptEntry;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * File-backed {@link MCAgentsProvider.StorageBackend} for the {@code plugins/MCAgents} folder.
 *
 * <p>Categories are stored in {@code categories.json}. All prompts — free-form and
 * tool-limited alike — live in a single {@code prompts.json}, shaped as
 * {@code {"id": {"prompt": "...", "tools": ["tool1", "tool2"]}}}. Entries whose {@code tools}
 * array is non-empty are limited to those tools when run. Keeping the concrete file formats here
 * lets the pure Java provider stay format agnostic.</p>
 */
public class FileStorageBackend implements MCAgentsProvider.StorageBackend {

    /**
     * The JSON codec used for both registries. Pretty printed because an
     * operator edits the files by hand, and given a custom prompt reader so an
     * entry written in the older shape still loads.
     */
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .registerTypeAdapter(PromptJson.class, new PromptJsonDeserializer())
            .create();
    /**
     * The shape {@code categories.json} is parsed into: category id to
     * description, insertion ordered so the file keeps its hand-written order.
     */
    private static final Type CATEGORY_MAP_TYPE = new TypeToken<LinkedHashMap<String, String>>() {}.getType();
    /**
     * The shape {@code prompts.json} is parsed into: prompt id to entry,
     * insertion ordered so the file keeps its hand-written order.
     */
    private static final Type PROMPT_MAP_TYPE = new TypeToken<LinkedHashMap<String, PromptJson>>() {}.getType();

    /** JSON shape of one prompts.json entry: the prompt text and a list of tool names. */
    private static final class PromptJson {
        String prompt;
        List<String> tools;

        PromptJson(String prompt, List<String> tools) {
            this.prompt = prompt;
            this.tools = tools;
        }
    }

    /**
     * Reads a {@link PromptJson} entry, taking {@code tools} as a JSON array. A non-array value is
     * ignored so one bad entry never fails the whole file.
     */
    private static final class PromptJsonDeserializer implements JsonDeserializer<PromptJson> {
        /** {@inheritDoc} */
        @Override
        public PromptJson deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) {
            JsonObject obj = json.getAsJsonObject();
            JsonElement promptEl = obj.get("prompt");
            String prompt = (promptEl != null && !promptEl.isJsonNull()) ? promptEl.getAsString() : "";
            return new PromptJson(prompt, readToolList(obj.get("tools")));
        }
    }

    /**
     * Normalises a {@code tools} JSON value into a trimmed, non-empty list of tool names from a JSON
     * array. A missing or non-array value yields an empty list (the full workflow).
     */
    private static List<String> readToolList(JsonElement toolsEl) {
        List<String> tools = new ArrayList<>();
        if (toolsEl == null || !toolsEl.isJsonArray()) {
            return tools;
        }
        for (JsonElement element : toolsEl.getAsJsonArray()) {
            if (element != null && !element.isJsonNull()) {
                String name = element.getAsString().trim();
                if (!name.isEmpty()) {
                    tools.add(name);
                }
            }
        }
        return tools;
    }

    /**
     * The plugin data folder both registry files live in.
     */
    private final File dataDir;
    /**
     * The {@code categories.json} file.
     */
    private final File categoriesFile;
    /**
     * The {@code prompts.json} file holding the console's server prompts.
     */
    private final File promptsFile;
    /**
     * The plugin logger used to report a file that could not be read or
     * written.
     */
    private final Logger logger;

    /**
     * Constructs the backend over the two registry files in the data folder.
     *
     * @param dataDir The plugin data folder ({@code plugins/MCAgents}).
     * @param logger  The plugin logger.
     */
    public FileStorageBackend(File dataDir, Logger logger) {
        this.dataDir = dataDir;
        this.categoriesFile = new File(dataDir, "categories.json");
        this.promptsFile = new File(dataDir, "prompts.json");
        this.logger = logger;
    }

    /** {@inheritDoc} */
    @Override
    public synchronized void persistCategory(String categoryId, String description) {
        try {
            Map<String, String> categories = readCategories();
            categories.put(categoryId, description);
            ensureDir();
            Files.writeString(categoriesFile.toPath(), GSON.toJson(categories), StandardCharsets.UTF_8);
        } catch (Exception e) {
            logger.warning("Failed to persist category '" + categoryId + "' to categories.json: " + e.getMessage());
        }
    }

    /** {@inheritDoc} */
    @Override
    public synchronized void persistPrompt(PromptEntry entry) {
        try {
            Map<String, PromptJson> entries = readPromptFile();
            entries.put(entry.id(), new PromptJson(entry.prompt(), new ArrayList<>(entry.tools())));
            writePromptFile(entries);
        } catch (Exception e) {
            logger.warning("Failed to persist prompt '" + entry.id() + "' to prompts.json: " + e.getMessage());
        }
    }

    /**
     * Loads all prompts from {@code prompts.json} into the provider. On first run the file is
     * created with default entries (a free-form example plus tool-limited examples covering
     * one, two, and three tools), and any entries found in the legacy {@code prompts.yml} and
     * {@code test_tools.yml} files are migrated into it.
     *
     * @param provider The provider to load prompts into.
     */
    public void loadPromptsInto(MCAgentsProvider provider) {
        if (!promptsFile.exists()) {
            Map<String, PromptJson> entries = new LinkedHashMap<>();
            entries.put("example", new PromptJson(
                    "What is the weather like in Bangkok right now, and what time is it on the server?", List.of()));
            entries.put("mcai_token_get", new PromptJson(
                    "What is my current AI token status?", List.of("get_token")));
            entries.put("mcai_platform_create", new PromptJson(
                    "Create a new AI platform named OpenAI with the URL https://api.openai.com/v1.", List.of("create_platform")));
            entries.put("mcai_model_create", new PromptJson(
                    "Register the model gpt-4o under the OpenAI platform.", List.of("create_model")));
            entries.put("example_two_tools", new PromptJson(
                    "Create a new AI platform named OpenAI with the URL https://api.openai.com/v1, then register the model gpt-4o under it.",
                    List.of("create_platform", "create_model")));
            entries.put("example_three_tools", new PromptJson(
                    "Create a new AI platform named OpenAI with the URL https://api.openai.com/v1, register the model gpt-4o under it, then tell me my current AI token status.",
                    List.of("create_platform", "create_model", "get_token")));

            migrateLegacyYaml(entries, new File(dataDir, "prompts.yml"));
            migrateLegacyYaml(entries, new File(dataDir, "test_tools.yml"));

            writePromptFile(entries);
            logger.info("Created default prompts.json in " + dataDir.getName() + ".");
        }

        for (Map.Entry<String, PromptJson> e : readPromptFile().entrySet()) {
            PromptJson value = e.getValue();
            provider.loadPrompt(new PromptEntry(e.getKey(),
                    value.prompt == null ? "" : value.prompt,
                    value.tools == null ? List.of() : value.tools));
        }
    }

    /**
     * Copies every entry of a legacy YAML registry file into the given map (overwriting the
     * built-in defaults so user edits survive the migration). The legacy file itself is left
     * in place untouched.
     */
    private void migrateLegacyYaml(Map<String, PromptJson> entries, File legacyFile) {
        if (!legacyFile.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(legacyFile);
        for (String id : yaml.getKeys(false)) {
            entries.put(id, new PromptJson(
                    yaml.getString(id + ".prompt", ""),
                    MCAgentsProvider.parseToolList(yaml.getString(id + ".tools", ""))));
        }
        logger.info("Migrated " + yaml.getKeys(false).size() + " entries from legacy " + legacyFile.getName() + " into prompts.json.");
    }

    /**
     * Reads {@code categories.json}.
     *
     * <p>A missing, unreadable, or malformed file yields an empty map rather
     * than an exception, so a broken registry never stops the plugin from
     * enabling.</p>
     *
     * @return The stored categories, empty when the file could not be read.
     */
    private Map<String, String> readCategories() {
        if (!categoriesFile.exists()) {
            return new LinkedHashMap<>();
        }
        try {
            String content = Files.readString(categoriesFile.toPath(), StandardCharsets.UTF_8);
            Map<String, String> parsed = GSON.fromJson(content, CATEGORY_MAP_TYPE);
            return parsed != null ? parsed : new LinkedHashMap<>();
        } catch (Exception e) {
            logger.warning("Failed to read categories.json: " + e.getMessage());
            return new LinkedHashMap<>();
        }
    }

    /**
     * Reads {@code prompts.json}, tolerating a missing or malformed file the
     * same way as the category file.
     *
     * @return The stored prompts, empty when the file could not be read.
     */
    private synchronized Map<String, PromptJson> readPromptFile() {
        if (!promptsFile.exists()) {
            return new LinkedHashMap<>();
        }
        try {
            String content = Files.readString(promptsFile.toPath(), StandardCharsets.UTF_8);
            Map<String, PromptJson> parsed = GSON.fromJson(content, PROMPT_MAP_TYPE);
            return parsed != null ? parsed : new LinkedHashMap<>();
        } catch (Exception e) {
            logger.warning("Failed to read prompts.json: " + e.getMessage());
            return new LinkedHashMap<>();
        }
    }

    /**
     * Writes the whole prompt registry back, creating the data folder first.
     * A failure is logged rather than thrown, so a read-only data folder never
     * breaks the operation that triggered the save.
     *
     * @param entries The registry to write.
     */
    private synchronized void writePromptFile(Map<String, PromptJson> entries) {
        try {
            ensureDir();
            Files.writeString(promptsFile.toPath(), GSON.toJson(entries), StandardCharsets.UTF_8);
        } catch (Exception e) {
            logger.warning("Failed to write prompts.json: " + e.getMessage());
        }
    }

    /**
     * Creates the plugin data folder when it does not exist yet.
     */
    private void ensureDir() {
        if (!dataDir.exists()) {
            dataDir.mkdirs();
        }
    }
}
