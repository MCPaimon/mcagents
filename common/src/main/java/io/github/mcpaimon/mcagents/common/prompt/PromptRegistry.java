package io.github.mcpaimon.mcagents.common.prompt;

import io.github.mcengine.mclibs.api.agent.SavedPrompt;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Logger;

/** The prompts the server owner saved, in memory and kept somewhere else. */
public final class PromptRegistry {

    private volatile Map<String, SavedPrompt> prompts = new ConcurrentHashMap<>();
    private final Logger logger;
    private final Supplier<Optional<List<SavedPrompt>>> read;
    private final Consumer<SavedPrompt> save;

    /**
     * Creates an empty registry.
     *
     * @param logger Where a skipped duplicate is reported.
     * @param read   Reads the prompts that are kept, empty when it cannot.
     * @param save   Keeps a new or changed prompt.
     */
    public PromptRegistry(Logger logger, Supplier<Optional<List<SavedPrompt>>> read, Consumer<SavedPrompt> save) {
        this.logger = logger;
        this.read = read;
        this.save = save;
    }

    /**
     * Replaces every prompt with those that are kept; the first of an id wins.
     *
     * @return False when they could not be read, which changes nothing.
     */
    public boolean reload() {
        Optional<List<SavedPrompt>> kept = this.read.get();
        kept.ifPresent(this::replace);
        return kept.isPresent();
    }

    private void replace(List<SavedPrompt> saved) {
        Map<String, SavedPrompt> loaded = new ConcurrentHashMap<>();
        saved.forEach(prompt -> loaded.putIfAbsent(prompt.id(), prompt));
        this.prompts = loaded;
    }

    /**
     * Adds a new prompt and keeps it. A taken id is left as it is.
     *
     * @param prompt The prompt.
     * @return False when the id is blank or taken.
     */
    public boolean register(SavedPrompt prompt) {
        if (prompt.id() == null || prompt.id().isBlank()) {
            return false;
        }
        if (this.prompts.putIfAbsent(prompt.id(), prompt) != null) {
            this.logger.info("Prompt '" + prompt.id() + "' already exists; registration skipped.");
            return false;
        }
        this.save.accept(prompt);
        return true;
    }

    /**
     * Changes the tools of a prompt and keeps it.
     *
     * @param id    The prompt id.
     * @param tools The tool names.
     * @return False when there is no such prompt.
     */
    public boolean updateTools(String id, List<String> tools) {
        SavedPrompt updated = this.prompts.computeIfPresent(id,
                (key, prompt) -> new SavedPrompt(id, prompt.prompt(), tools));
        if (updated == null) {
            return false;
        }
        this.save.accept(updated);
        return true;
    }

    /**
     * Finds a prompt.
     *
     * @param id The prompt id.
     * @return The prompt, or empty when there is none.
     */
    public Optional<SavedPrompt> find(String id) {
        return Optional.ofNullable(this.prompts.get(id));
    }

    /** {@return a snapshot of the ids} */
    public List<String> ids() {
        return List.copyOf(this.prompts.keySet());
    }
}
