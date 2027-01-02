package io.github.mcpaimon.mcagents.bukkit.storage;

import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.common.text.ErrorText;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.logging.Logger;

/** The server's prompts in the settings, below {@code prompts}. */
public final class PromptSettings {

    private static final String BLOCK = "prompts";

    private final Supplier<ConfigurationSection> settings;
    private final BiConsumer<String, Object> save;
    private final Logger logger;

    /**
     * Points at the settings.
     *
     * @param settings Reads the settings of MCAgents again.
     * @param save     Changes a setting: its path and value, null to remove it.
     * @param logger   Where a failure is reported.
     */
    public PromptSettings(Supplier<ConfigurationSection> settings, BiConsumer<String, Object> save, Logger logger) {
        this.settings = settings;
        this.save = save;
        this.logger = logger;
    }

    /** {@return the prompts, empty when the settings cannot be read} */
    public Optional<List<SavedPrompt>> load() {
        ConfigurationSection block;
        try {
            block = this.settings.get().getConfigurationSection(BLOCK);
        } catch (RuntimeException e) {
            this.logger.warning("The prompts of the server were not read: " + ErrorText.of(e));
            return Optional.empty();
        }
        return Optional.of(block == null ? List.of() : block.getKeys(false).stream().filter(block::isConfigurationSection)
                .map(id -> new SavedPrompt(id, block.getString(id + ".prompt", ""), block.getStringList(id + ".tools"))).toList());
    }

    /**
     * Saves a prompt, in place of the one with its id.
     *
     * @param prompt The prompt.
     */
    public void save(SavedPrompt prompt) {
        this.save.accept(BLOCK + '.' + prompt.id(), Map.of("prompt", prompt.prompt(), "tools", prompt.tools()));
    }

    /**
     * Removes a prompt, also one of the defaults.
     *
     * @param id Its id.
     */
    public void delete(String id) {
        this.save.accept(BLOCK + '.' + id, null);
    }
}
