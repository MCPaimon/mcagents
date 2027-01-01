package io.github.mcpaimon.mcagents.bukkit.storage;

import io.github.mcpaimon.mcagents.bukkit.DefaultSettings;
import io.github.mcengine.mclibs.api.agent.AgentsSettings;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcpaimon.mcagents.bukkit.config.ProviderConfig;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The prompts, categories and models of the shipped settings, and how they are saved. */
class PromptSettingsTest {

    private static final Logger LOGGER = Logger.getLogger("test");

    private final YamlConfiguration shipped = YamlConfiguration.loadConfiguration(
            new java.io.StringReader(DefaultSettings.YAML));
    private final Map<String, Object> saved = new HashMap<>();

    @Test
    void readsTheShippedPrompts() {
        List<SavedPrompt> prompts = new PromptSettings(() -> this.shipped, this.saved::put, LOGGER).load().orElseThrow();
        assertEquals(List.of("example", "mcai_token_get", "mcai_model_create", "example_two_tools"),
                prompts.stream().map(SavedPrompt::id).toList());
        assertEquals(List.of("create_model", "get_token"), prompts.getLast().tools());
    }

    @Test
    void savesAPromptBelowItsId() {
        new PromptSettings(() -> this.shipped, this.saved::put, LOGGER).save(new SavedPrompt("daily", "Hi", List.of("a")));
        assertEquals(Map.of("prompts.daily", Map.of("prompt", "Hi", "tools", List.of("a"))), this.saved);
    }

    @Test
    void settingsThatCannotBeReadAreNoEmptyList() {
        assertEquals(Optional.empty(), new PromptSettings(() -> { throw new IllegalStateException("down"); }, this.saved::put, LOGGER).load());
        assertEquals(Optional.of(List.of()), new PromptSettings(YamlConfiguration::new, this.saved::put, LOGGER).load());
    }

    @Test
    void readsTheShippedCategoriesAndKeepsRunningWhenOneCannotBeSaved() {
        Map<String, String> categories = new CategorySettings(this.shipped, this.saved::put, LOGGER).load();
        assertEquals(5, categories.size());
        assertEquals("Administrative tools that require operator (OP) permissions.", categories.get("admin"));
        new CategorySettings(this.shipped, this.saved::put, LOGGER).save("shop", "Shops");
        assertEquals(Map.of("categories.shop", "Shops"), this.saved);
        assertDoesNotThrow(() -> new CategorySettings(this.shipped, (path, value) -> { throw new IllegalArgumentException("no"); }, LOGGER)
                .save("a b", "Shops"));
    }

    @Test
    void theShippedSettingsHaveAModelToChooseAndAGuard() {
        assertEquals(List.of("openrouter/free"), ProviderConfig.alternatives(this.shipped));
        assertEquals(5, ProviderConfig.read(this.shipped, new AgentsSettings(null, Map.of())).maxIterations());
        assertTrue(this.shipped.getString("guard.prompt").startsWith("These rules come first"));
        assertFalse(this.shipped.getString("guard.prompt").contains("\n"));
    }
}
