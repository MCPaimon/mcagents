package io.github.mcpaimon.mcagents.bukkit.storage;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

/** The server's prompts in {@code prompts.json}. */
public final class PromptFile {

    private static final List<SavedPrompt> EXAMPLES = List.of(
            new SavedPrompt("example",
                    "What is the weather like in Bangkok right now, and what time is it on the server?", List.of()),
            new SavedPrompt("mcai_token_get", "What is my current AI token status?", List.of("get_token")),
            new SavedPrompt("mcai_model_create",
                    "Register the OpenRouter model deepseek/deepseek-v4-flash.", List.of("create_model")),
            new SavedPrompt("example_two_tools",
                    "Register the OpenRouter model deepseek/deepseek-v4-flash, then tell me my current AI token status.",
                    List.of("create_model", "get_token")));

    private final JsonMapFile file;

    /**
     * Points at the file.
     *
     * @param dataFolder The plugin folder.
     * @param logger     Where problems are reported.
     */
    public PromptFile(Path dataFolder, Logger logger) {
        this.file = new JsonMapFile(dataFolder.resolve("prompts.json"), logger);
    }

    /** {@return the prompts, empty when the file cannot be read; it is written with examples when missing} */
    public Optional<List<SavedPrompt>> load() {
        JsonObject examples = new JsonObject();
        EXAMPLES.forEach(prompt -> examples.add(prompt.id(), toJson(prompt)));
        return this.file.load(examples).map(entries -> entries.entrySet().stream()
                .filter(entry -> entry.getValue().isJsonObject())
                .map(entry -> read(entry.getKey(), entry.getValue().getAsJsonObject())).toList());
    }

    /**
     * Adds a prompt to the file, or replaces it.
     *
     * @param prompt The prompt.
     */
    public void save(SavedPrompt prompt) {
        this.file.put(prompt.id(), toJson(prompt));
    }

    private static JsonObject toJson(SavedPrompt prompt) {
        JsonArray tools = new JsonArray();
        prompt.tools().forEach(tools::add);
        JsonObject entry = new JsonObject();
        entry.addProperty("prompt", prompt.prompt());
        entry.add("tools", tools);
        return entry;
    }

    /** An owner may have left a part out or written it wrongly; that part counts as empty. */
    private static SavedPrompt read(String id, JsonObject entry) {
        JsonElement prompt = entry.get("prompt");
        List<String> tools = !(entry.get("tools") instanceof JsonArray names) ? List.of()
                : names.asList().stream().filter(JsonElement::isJsonPrimitive)
                        .map(name -> name.getAsString().trim()).filter(name -> !name.isEmpty()).toList();
        return new SavedPrompt(id, prompt != null && prompt.isJsonPrimitive() ? prompt.getAsString() : "", tools);
    }
}
