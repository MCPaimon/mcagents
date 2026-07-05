package io.github.mcpaimon.bukkit.manager;

import io.github.mcpaimon.bukkit.storage.FileStorageBackend;
import io.github.mcpaimon.common.MCAgentsProvider;
import io.github.mcpaimon.common.MCAgentsProvider.PromptEntry;

/**
 * Exposes the prompt registry held by the provider, backed by the single
 * {@code plugins/MCAgents/prompts.json} file. Entries that name tools are
 * limited to those tools when run; entries without tools are free-form prompts.
 */
public class PromptTestManager {

    private final MCAgentsProvider provider;
    private final FileStorageBackend storageBackend;

    public PromptTestManager(MCAgentsProvider provider, FileStorageBackend storageBackend) {
        this.provider = provider;
        this.storageBackend = storageBackend;
    }

    /**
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
