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
    private final Consumer<String> delete;

    /**
     * Creates an empty registry.
     *
     * @param logger Where a skipped duplicate is reported.
     * @param read   Reads the prompts that are kept, empty when it cannot.
     * @param save   Keeps a new or changed prompt.
     * @param delete Forgets the prompt of an id.
     */
    public PromptRegistry(Logger logger, Supplier<Optional<List<SavedPrompt>>> read, Consumer<SavedPrompt> save,
                          Consumer<String> delete) {
        this.logger = logger;
        this.read = read;
        this.save = save;
        this.delete = delete;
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
        return find(id).map(prompt -> update(new SavedPrompt(id, prompt.prompt(), tools))).orElse(false);
    }

    /**
     * Replaces the text and the tools of a prompt and keeps it.
     *
     * @param prompt The prompt as it shall be.
     * @return False when there is no prompt of its id.
     */
    public boolean update(SavedPrompt prompt) {
        if (this.prompts.computeIfPresent(prompt.id(), (id, old) -> prompt) == null) {
            return false;
        }
        this.save.accept(prompt);
        return true;
    }

    /**
     * Deletes a prompt, also one of the defaults.
     *
     * @param id The prompt id.
     * @return False when there is no such prompt.
     */
    public boolean delete(String id) {
        if (this.prompts.remove(id) == null) {
            return false;
        }
        this.delete.accept(id);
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
