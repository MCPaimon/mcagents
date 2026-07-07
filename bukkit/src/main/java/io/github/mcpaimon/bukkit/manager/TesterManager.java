package io.github.mcpaimon.bukkit.manager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.reflect.TypeToken;
import io.github.mcpaimon.common.MCAgentsProvider;

import java.io.File;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Loads and exposes the automated test registry backed by {@code plugins/MCAgents/tester.json}.
 *
 * <p>The file groups test prompts by plugin name, so several plugins (this one and any extension)
 * can register their own regression prompts in one place:</p>
 *
 * <pre>{@code
 * {
 *   "mcagents": {
 *     "test_prompt_1": { "prompt": "Hello AI, please test this logic.", "tools": ["tool_1", "tool_2"] },
 *     "test_prompt_2": { "prompt": "Another test message.", "tools": ["tool_1"] }
 *   }
 * }
 * }</pre>
 *
 * <p>On first run the file is created with a working example for the {@code mcagents} plugin. The
 * {@code tools} value is read as a JSON array, but a legacy comma-separated string is also accepted
 * so hand-written files keep loading. Each entry limits the AI to exactly the named tools when the
 * test runs; an empty list runs the full category and tool selection workflow.</p>
 */
public class TesterManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type TESTER_MAP_TYPE =
            new TypeToken<LinkedHashMap<String, LinkedHashMap<String, TesterJson>>>() {}.getType();

    /** JSON shape of one test entry: the prompt text and the tools the AI may use. */
    private static final class TesterJson {
        String prompt;
        // Kept as a raw element so both a JSON array and a legacy comma-separated string parse.
        JsonElement tools;
    }

    /**
     * One resolved test: the prompt to send and the exact tool names it is limited to
     * (empty means the full tool selection workflow).
     */
    public record TesterEntry(String id, String prompt, List<String> tools) {
        public TesterEntry {
            tools = (tools == null) ? List.of() : List.copyOf(tools);
        }
    }

    private final File testerFile;
    private final Logger logger;

    /** Plugin name -> (prompt id -> entry), insertion ordered for predictable reporting. */
    private final Map<String, Map<String, TesterEntry>> tests = new LinkedHashMap<>();

    /**
     * @param dataDir The plugin data folder ({@code plugins/MCAgents}).
     * @param logger  The plugin logger.
     */
    public TesterManager(File dataDir, Logger logger) {
        this.testerFile = new File(dataDir, "tester.json");
        this.logger = logger;
        if (!dataDir.exists()) {
            dataDir.mkdirs();
        }
        load();
    }

    /**
     * Creates the default {@code tester.json} when missing, then reads every registered test into
     * memory, replacing any previously loaded entries.
     */
    public synchronized void load() {
        if (!testerFile.exists()) {
            writeDefault();
        }
        this.tests.clear();
        Map<String, LinkedHashMap<String, TesterJson>> parsed = readFile();
        for (Map.Entry<String, LinkedHashMap<String, TesterJson>> pluginEntry : parsed.entrySet()) {
            String plugin = pluginEntry.getKey();
            Map<String, TesterJson> rawTests = pluginEntry.getValue();
            if (plugin == null || rawTests == null) {
                continue;
            }
            Map<String, TesterEntry> resolved = new LinkedHashMap<>();
            for (Map.Entry<String, TesterJson> testEntry : rawTests.entrySet()) {
                String id = testEntry.getKey();
                TesterJson value = testEntry.getValue();
                if (id == null || value == null) {
                    continue;
                }
                resolved.put(id, new TesterEntry(id,
                        value.prompt == null ? "" : value.prompt,
                        readToolList(value.tools)));
            }
            this.tests.put(plugin, resolved);
        }
    }

    /**
     * Reloads the registry from disk, replacing the in-memory entries.
     */
    public synchronized void reload() {
        load();
    }

    /**
     * @return An insertion-ordered snapshot of the registered plugin names.
     */
    public synchronized Set<String> getPluginNames() {
        return new LinkedHashSet<>(this.tests.keySet());
    }

    /**
     * @param plugin The plugin name (a top-level key in {@code tester.json}).
     * @return The tests registered for the plugin keyed by id, or {@code null} when the plugin has
     *         no section. The returned map is a copy and safe to iterate.
     */
    public synchronized Map<String, TesterEntry> getPluginTests(String plugin) {
        Map<String, TesterEntry> pluginTests = (plugin == null) ? null : this.tests.get(plugin);
        return pluginTests == null ? null : new LinkedHashMap<>(pluginTests);
    }

    /**
     * @param plugin The plugin name.
     * @param id     The test id within that plugin.
     * @return The matching test, or {@code null} when either the plugin or id is unknown.
     */
    public synchronized TesterEntry getTest(String plugin, String id) {
        Map<String, TesterEntry> pluginTests = (plugin == null) ? null : this.tests.get(plugin);
        return pluginTests == null ? null : pluginTests.get(id);
    }

    /**
     * @param plugin The plugin name.
     * @return The registered test ids for the plugin, or an empty list when the plugin is unknown.
     */
    public synchronized List<String> getTestIds(String plugin) {
        Map<String, TesterEntry> pluginTests = (plugin == null) ? null : this.tests.get(plugin);
        return pluginTests == null ? Collections.emptyList() : new ArrayList<>(pluginTests.keySet());
    }

    private Map<String, LinkedHashMap<String, TesterJson>> readFile() {
        if (!testerFile.exists()) {
            return new LinkedHashMap<>();
        }
        try {
            String content = Files.readString(testerFile.toPath(), StandardCharsets.UTF_8);
            Map<String, LinkedHashMap<String, TesterJson>> parsed = GSON.fromJson(content, TESTER_MAP_TYPE);
            return parsed != null ? parsed : new LinkedHashMap<>();
        } catch (Exception e) {
            logger.warning("Failed to read tester.json: " + e.getMessage());
            return new LinkedHashMap<>();
        }
    }

    private void writeDefault() {
        // A working example for the mcagents plugin itself, using real built-in tools.
        String defaultJson = """
                {
                  "mcagents": {
                    "token_status": {
                      "prompt": "What is my current AI token status?",
                      "tools": ["get_token"]
                    },
                    "create_platform_and_model": {
                      "prompt": "Create a new AI platform named OpenAI with the URL https://api.openai.com/v1, then register the model gpt-4o under it.",
                      "tools": ["create_platform", "create_model"]
                    }
                  }
                }
                """;
        try {
            Files.writeString(testerFile.toPath(), defaultJson, StandardCharsets.UTF_8);
            logger.info("Created default tester.json in " + testerFile.getParentFile().getName() + ".");
        } catch (Exception e) {
            logger.warning("Failed to write default tester.json: " + e.getMessage());
        }
    }

    /**
     * Normalises a {@code tools} JSON value into a trimmed, non-empty list of tool names, accepting
     * a JSON array (current format) or a comma-separated string (legacy/hand-written form).
     */
    private static List<String> readToolList(JsonElement toolsEl) {
        List<String> tools = new ArrayList<>();
        if (toolsEl == null || toolsEl.isJsonNull()) {
            return tools;
        }
        if (toolsEl.isJsonArray()) {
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
        return MCAgentsProvider.parseToolList(toolsEl.getAsString());
    }
}
