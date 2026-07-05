package io.github.mcpaimon.bukkit.manager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/**
 * Manages the loading, caching, and timed-clearing of test prompts.
 */
public class PromptTestManager {

    private final Plugin plugin;
    private final File promptsFolder;
    private final Gson gson;
    
    private volatile Map<String, String> cachedPrompts;
    private volatile long lastAccessedTime;
    private BukkitTask cacheClearTask;

    public PromptTestManager(Plugin plugin) {
        this.plugin = plugin;
        this.promptsFolder = new File(plugin.getDataFolder().getParentFile(), "MCAI/prompts");
        this.gson = new Gson();
        this.cachedPrompts = null;
        
        startCacheMonitor();
    }

    /**
     * Retrieves all prompt keys for tab completion.
     * Loads from disk if the cache is currently empty.
     */
    public List<String> getPromptKeys() {
        updateAccessTime();
        if (cachedPrompts == null) {
            loadPromptsToMemory();
        }
        return new ArrayList<>(cachedPrompts.keySet());
    }

    /**
     * Retrieves a specific prompt string by its key.
     */
    public String getPrompt(String key) {
        updateAccessTime();
        if (cachedPrompts == null) {
            loadPromptsToMemory();
        }
        return cachedPrompts.get(key);
    }

    /**
     * Forcefully reloads all prompts from the JSON files.
     */
    public void reloadPrompts() {
        loadPromptsToMemory();
        updateAccessTime();
        plugin.getLogger().info("Test prompts reloaded successfully.");
    }

    /**
     * Loads all JSON files from the prompts folder into memory.
     * Generates a default example file if the directory is empty or newly created.
     */
    private synchronized void loadPromptsToMemory() {
        if (cachedPrompts != null) return;
        
        Map<String, String> newCache = new HashMap<>(); // Local scope, does not need to be ConcurrentHashMap
        
        if (!promptsFolder.exists()) {
            promptsFolder.mkdirs();
        }

        File[] files = promptsFolder.listFiles((dir, name) -> name.endsWith(".json"));
        
        // Create default example file if no JSON files are found
        if (files == null || files.length == 0) {
            createDefaultExampleFile();
            files = promptsFolder.listFiles((dir, name) -> name.endsWith(".json"));
        }

        if (files != null) {
            for (File file : files) {
                try {
                    String content = Files.readString(file.toPath(), StandardCharsets.UTF_8);
                    JsonObject jsonObject = gson.fromJson(content, JsonObject.class);
                    if (jsonObject != null) {
                        for (String key : jsonObject.keySet()) {
                            newCache.put(key, jsonObject.get(key).getAsString());
                        }
                    }
                } catch (IOException e) {
                    plugin.getLogger().log(Level.SEVERE, "Failed to load prompt file: " + file.getName(), e);
                }
            }
        }
        
        cachedPrompts = newCache;
    }

    /**
     * Creates a default example.json file with grammatically corrected sample prompts.
     */
    private void createDefaultExampleFile() {
        File exampleFile = new File(promptsFolder, "example.json");
        try {
            JsonObject defaultPrompts = new JsonObject();
            defaultPrompts.addProperty("mcai_token_get", "What is my current token?");
            defaultPrompts.addProperty("mcai_platform_create", "Create the OpenAI platform for me.");
            defaultPrompts.addProperty("mcai_model_create", "Create the GPT-0 model for me.");

            Gson prettyGson = new GsonBuilder().setPrettyPrinting().create();
            String jsonContent = prettyGson.toJson(defaultPrompts);
            
            Files.writeString(exampleFile.toPath(), jsonContent, StandardCharsets.UTF_8);
            plugin.getLogger().info("Created default example.json in the prompts folder.");
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to create example.json file.", e);
        }
    }

    /**
     * Updates the last accessed timestamp to prevent cache clearing.
     */
    private void updateAccessTime() {
        this.lastAccessedTime = System.currentTimeMillis();
    }

    /**
     * Starts a repeating task to check if the cache has expired (5 minutes of inactivity).
     */
    private void startCacheMonitor() {
        if (cacheClearTask != null) {
            cacheClearTask.cancel();
        }
        
        // Check every 1 minute and execute asynchronously
        cacheClearTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            if (cachedPrompts != null) {
                long idleTime = System.currentTimeMillis() - lastAccessedTime;
                // 5 minutes in milliseconds
                if (idleTime >= 5 * 60 * 1000) {
                    cachedPrompts = null;
                    plugin.getLogger().info("Prompt cache cleared from memory due to 5 minutes of inactivity.");
                }
            }
        }, 1200L, 1200L); // 1200 ticks = 1 minute
    }
}
