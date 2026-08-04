package io.github.mcpaimon.mcagents.bukkit.manager;

import io.github.mcpaimon.mcagents.bukkit.storage.FileStorageBackend;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.PromptEntry;

/**
 * Exposes the prompt registry held by the provider, backed by the single
 * {@code plugins/MCAgents/prompts.json} file. Entries that name tools are
 * limited to those tools when run; entries without tools are free-form prompts.
 */
public class PromptManager {

    /**
     * The provider holding the in-memory prompt registry.
     */
    private final MCAgentsProvider provider;
    /**
     * The backing {@code prompts.json} store, reread on reload.
     */
    private final FileStorageBackend storageBackend;

    /**
     * Constructs the manager.
     *
     * @param provider       The provider holding the prompt registry.
     * @param storageBackend The store the registry is loaded from.
     */
    public PromptManager(MCAgentsProvider provider, FileStorageBackend storageBackend) {
        this.provider = provider;
        this.storageBackend = storageBackend;
    }

    /**
     * Looks a registered prompt up by its id.
     *
     * @param key The prompt id.
     * @return The prompt entry, or {@code null} if none is registered under the key.
     */
    public PromptEntry getPrompt(String key) {
        return provider.getPrompt(key);
    }

    /**
     * Reloads the prompt registry from disk, replacing the in-memory entries.
     */
    public void reloadPrompts() {
        provider.clearPrompts();
        storageBackend.loadPromptsInto(provider);
    }
}
