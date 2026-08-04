package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * The in-memory registry of reusable server prompts, backing
 * {@code prompts.json}.
 *
 * <p>These are the console's prompts. A player's prompts belong to their
 * account and live in the database instead, which is why nothing here takes an
 * account: this registry is server-wide.</p>
 *
 * <p>Loading and registering are deliberately separate. Loading fills the map
 * from a file that already exists, while registering also writes the entry
 * back, so re-reading {@code prompts.json} never rewrites it.</p>
 *
 * <p><strong>Internal.</strong> This package sits behind
 * {@link io.github.mcpaimon.mcagents.common.MCAgentsProvider}: it is public only
 * because the provider lives in the parent package, and no module outside
 * {@code common} may name it. That boundary is enforced by
 * {@code ArchitectureBoundaryTest}, the same way the storage backends and the
 * workflow client are kept out of reach.</p>
 */
public final class PromptRegistry {

    /**
     * A thread-safe map of reusable prompts, keyed by id.
     */
    private final Map<String, MCAgentsProvider.PromptEntry> prompts = new ConcurrentHashMap<>();

    /**
     * The plugin logger, used to report a skipped duplicate.
     */
    private final Logger logger;

    /**
     * Where a newly registered prompt is written back to, when the platform
     * layer supplied a store. Null means memory only.
     */
    private volatile MCAgentsProvider.StorageBackend storageBackend;

    /**
     * Builds an empty registry.
     *
     * @param logger The plugin logger used to report a skipped duplicate.
     */
    public PromptRegistry(Logger logger) {
        this.logger = logger;
    }

    /**
     * Sets the store newly registered prompts are persisted to.
     *
     * @param storageBackend The backend implementation, or {@code null} to disable persistence.
     */
    public void setStorageBackend(MCAgentsProvider.StorageBackend storageBackend) {
        this.storageBackend = storageBackend;
    }

    /**
     * Adds a prompt in memory only, without persisting it.
     *
     * @param entry The prompt entry to load.
     * @return {@code true} if the prompt was newly added, {@code false} if the id already existed.
     */
    public boolean load(MCAgentsProvider.PromptEntry entry) {
        return entry != null && this.prompts.putIfAbsent(entry.id(), entry) == null;
    }

    /**
     * Adds a prompt and persists it, leaving an existing id untouched.
     *
     * @param id     The unique prompt id.
     * @param prompt The prompt text.
     * @param tools  The tool names this prompt should be limited to; empty to use the full workflow.
     * @return {@code true} if newly added, {@code false} if the id already existed.
     */
    public boolean register(String id, String prompt, List<String> tools) {
        if (id == null || id.isBlank()) {
            return false;
        }
        MCAgentsProvider.PromptEntry entry = new MCAgentsProvider.PromptEntry(id, prompt, tools == null ? List.of() : List.copyOf(tools));
        if (this.prompts.putIfAbsent(id, entry) != null) {
            this.logger.info("Prompt '" + id + "' already exists; registration skipped.");
            return false;
        }
        persist(entry);
        return true;
    }

    /**
     * Replaces the tool list of a registered prompt and persists the change,
     * leaving the prompt text untouched.
     *
     * @param id    The prompt id.
     * @param tools The new tool list; empty for the full workflow.
     * @return {@code true} when the prompt existed and was updated.
     */
    public boolean updateTools(String id, List<String> tools) {
        MCAgentsProvider.PromptEntry existing = this.prompts.get(id);
        if (existing == null) {
            return false;
        }
        MCAgentsProvider.PromptEntry updated = new MCAgentsProvider.PromptEntry(id, existing.prompt(), tools);
        this.prompts.put(id, updated);
        persist(updated);
        return true;
    }

    /**
     * Empties the registry so it can be reloaded from disk.
     */
    public void clear() {
        this.prompts.clear();
    }

    /**
     * Looks a registered prompt up by its id.
     *
     * @param id The prompt id.
     * @return The prompt registered under that id, or {@code null} when none is.
     */
    public MCAgentsProvider.PromptEntry get(String id) {
        return this.prompts.get(id);
    }

    /**
     * Lists the ids of every registered prompt.
     *
     * @return A snapshot of the ids, unaffected by later registrations.
     */
    public List<String> ids() {
        return new ArrayList<>(this.prompts.keySet());
    }

    /**
     * Lists every registered prompt.
     *
     * @return A snapshot of the entries, unaffected by later registrations.
     */
    public List<MCAgentsProvider.PromptEntry> entries() {
        return new ArrayList<>(this.prompts.values());
    }

    /**
     * Writes one entry back to the store, when a store is set.
     *
     * @param entry The prompt to persist.
     */
    private void persist(MCAgentsProvider.PromptEntry entry) {
        MCAgentsProvider.StorageBackend backend = this.storageBackend;
        if (backend != null) {
            backend.persistPrompt(entry);
        }
    }
}
