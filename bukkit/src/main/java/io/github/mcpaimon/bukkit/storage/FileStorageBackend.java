package io.github.mcpaimon.bukkit.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import io.github.mcpaimon.common.MCAgentsProvider;
import io.github.mcpaimon.common.MCAgentsProvider.PromptEntry;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * File-backed {@link MCAgentsProvider.StorageBackend} for the {@code plugins/MCAgents} folder.
 *
 * <p>Categories are stored in {@code categories.json}; reusable prompts in {@code prompts.yml};
 * and tool-specific test prompts in {@code test_tools.yml}. Keeping the concrete file formats
 * here lets the pure Java provider stay format agnostic.</p>
 */
public class FileStorageBackend implements MCAgentsProvider.StorageBackend {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type CATEGORY_MAP_TYPE = new TypeToken<LinkedHashMap<String, String>>() {}.getType();

    private final File dataDir;
    private final File categoriesFile;
    private final File promptsFile;
    private final File testToolsFile;
    private final Logger logger;

    /**
     * @param dataDir The plugin data folder ({@code plugins/MCAgents}).
     * @param logger  The plugin logger.
     */
    public FileStorageBackend(File dataDir, Logger logger) {
        this.dataDir = dataDir;
        this.categoriesFile = new File(dataDir, "categories.json");
        this.promptsFile = new File(dataDir, "prompts.yml");
        this.testToolsFile = new File(dataDir, "test_tools.yml");
        this.logger = logger;
    }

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

    @Override
    public void persistPrompt(PromptEntry entry) {
        persistEntry(promptsFile, entry);
    }

    @Override
    public void persistTestTool(PromptEntry entry) {
        persistEntry(testToolsFile, entry);
    }

    private synchronized void persistEntry(File file, PromptEntry entry) {
        try {
            ensureDir();
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            yaml.set(entry.id() + ".prompt", entry.prompt());
            yaml.set(entry.id() + ".tools", String.join(", ", entry.tools()));
            yaml.save(file);
        } catch (IOException e) {
            logger.warning("Failed to persist entry '" + entry.id() + "' to " + file.getName() + ": " + e.getMessage());
        }
    }

    /**
     * Loads reusable prompts from {@code prompts.yml} into the provider, creating a default file
     * with an example entry if none exists yet.
     *
     * @param provider The provider to load prompts into.
     */
    public void loadPromptsInto(MCAgentsProvider provider) {
        if (!promptsFile.exists()) {
            List<PromptEntry> defaults = List.of(
                    new PromptEntry("example",
                            "What is the weather like in Bangkok right now, and what time is it on the server?",
                            List.of()));
            writeDefaults(promptsFile, defaults);
        }
        for (PromptEntry entry : readEntries(promptsFile)) {
            provider.loadPrompt(entry);
        }
    }

    /**
     * Loads tool-specific test prompts from {@code test_tools.yml} into the provider, creating a
     * default file with the built-in tool tests if none exists yet. Every test names the single
     * tool it exercises so running it only sends that tool to the AI.
     *
     * @param provider The provider to load test tools into.
     */
    public void loadTestToolsInto(MCAgentsProvider provider) {
        if (!testToolsFile.exists()) {
            List<PromptEntry> defaults = List.of(
                    new PromptEntry("mcai_token_get",
                            "What is my current AI token status?",
                            List.of("get_token")),
                    new PromptEntry("mcai_platform_create",
                            "Create a new AI platform named OpenAI with the URL https://api.openai.com/v1.",
                            List.of("create_platform")),
                    new PromptEntry("mcai_model_create",
                            "Register the model gpt-4o under the OpenAI platform.",
                            List.of("create_model")));
            writeDefaults(testToolsFile, defaults);
        }
        for (PromptEntry entry : readEntries(testToolsFile)) {
            provider.loadTestTool(entry);
        }
    }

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

    private List<PromptEntry> readEntries(File file) {
        List<PromptEntry> entries = new ArrayList<>();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (String id : yaml.getKeys(false)) {
            String prompt = yaml.getString(id + ".prompt", "");
            String toolsRaw = yaml.getString(id + ".tools", "");
            entries.add(new PromptEntry(id, prompt, parseTools(toolsRaw)));
        }
        return entries;
    }

    private void writeDefaults(File file, List<PromptEntry> defaults) {
        try {
            ensureDir();
            YamlConfiguration yaml = new YamlConfiguration();
            for (PromptEntry entry : defaults) {
                yaml.set(entry.id() + ".prompt", entry.prompt());
                yaml.set(entry.id() + ".tools", String.join(", ", entry.tools()));
            }
            yaml.save(file);
            logger.info("Created default " + file.getName() + " in " + dataDir.getName() + ".");
        } catch (IOException e) {
            logger.warning("Failed to create default " + file.getName() + ": " + e.getMessage());
        }
    }

    /** Splits a comma-separated tool list into trimmed, non-empty tool names. */
    private static List<String> parseTools(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> tools = new ArrayList<>(Arrays.asList(raw.split(",")));
        tools.replaceAll(String::trim);
        tools.removeIf(String::isBlank);
        return tools;
    }

    private void ensureDir() {
        if (!dataDir.exists()) {
            dataDir.mkdirs();
        }
    }
}
