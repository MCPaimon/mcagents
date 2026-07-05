package io.github.mcpaimon.bukkit.manager;

import io.github.mcpaimon.bukkit.storage.FileStorageBackend;
import io.github.mcpaimon.common.MCAgentsProvider;
import io.github.mcpaimon.common.MCAgentsProvider.PromptEntry;

import java.util.List;

/**
 * Exposes the reusable prompt and tool-specific test prompt registries held by the provider,
 * backed by {@code prompts.yml} and {@code test_tools.yml} under {@code plugins/MCAgents}.
 */
public class PromptTestManager {

    private final MCAgentsProvider provider;
    private final FileStorageBackend storageBackend;

    public PromptTestManager(MCAgentsProvider provider, FileStorageBackend storageBackend) {
        this.provider = provider;
        this.storageBackend = storageBackend;
    }

    /**
     * @return The ids of every registered tool-specific test prompt, for tab completion.
     */
    public List<String> getPromptKeys() {
        return provider.getTestToolIds();
    }

    /**
     * @param key The test prompt id.
     * @return The test prompt entry, or {@code null} if none is registered under the key.
     */
    public PromptEntry getTestTool(String key) {
        return provider.getTestTool(key);
    }

    /**
     * Reloads the reusable prompts and test prompts from disk, replacing the in-memory registries.
     */
    public void reloadPrompts() {
        provider.clearPromptRegistries();
        storageBackend.loadPromptsInto(provider);
        storageBackend.loadTestToolsInto(provider);
    }
}
