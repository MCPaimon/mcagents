package io.github.mcpaimon.mcagents.bukkit.config;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves how the {@code agents} block of {@code config.yml} is read, including
 * the fallback for files written before it existed.
 */
class AgentsConfigTest {

    /**
     * Parses a configuration file body.
     *
     * @param yaml The file body.
     * @return The loaded configuration.
     * @throws InvalidConfigurationException When the body is not valid YAML.
     */
    private static YamlConfiguration yaml(String yaml) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return config;
    }

    @Test
    void shippedPlaceholderMeansNoKey() throws InvalidConfigurationException {
        AgentsConfig config = AgentsConfig.read(yaml("agents:\n  model: openrouter/free\n  token: openrouter_api_key\n"));

        assertEquals("openrouter/free", config.model());
        assertEquals("", config.token());
        assertEquals(List.of("openrouter/free"), config.models());
        assertFalse(config.legacyKey());
    }

    @Test
    void configuredValuesAreUsed() throws InvalidConfigurationException {
        AgentsConfig config = AgentsConfig.read(yaml(
                "agents:\n  model: OpenAI/GPT-5\n  token: ' sk-or-123 '\nopenrouter:\n  models:\n    - openai/gpt-5\n    - deepseek/deepseek-v4-flash\n"));

        assertEquals("openai/gpt-5", config.model());
        assertEquals("sk-or-123", config.token());
        // The eight modalities the file leaves out run on the default model, so it is registered
        // too; the removed openrouter.models list is ignored.
        assertEquals(List.of("openai/gpt-5", "openrouter/free"), config.models());
    }

    @Test
    void legacyFileFallsBackToOldKeys() throws InvalidConfigurationException {
        AgentsConfig config = AgentsConfig.read(yaml(
                "server_openrouter_api_key: sk-or-legacy\nopenrouter:\n  models:\n    - deepseek/deepseek-v4-flash\n"));

        assertEquals(AgentsConfig.DEFAULT_MODEL, config.model());
        assertEquals("sk-or-legacy", config.token());
        assertTrue(config.legacyKey());
    }

    @Test
    void emptyFileUsesShippedDefaultModel() throws InvalidConfigurationException {
        AgentsConfig config = AgentsConfig.read(yaml("enable: true\n"));

        assertEquals(AgentsConfig.DEFAULT_MODEL, config.model());
        assertEquals("", config.token());
        assertFalse(config.legacyKey());
    }

    @Test
    void readsEveryModality() throws InvalidConfigurationException {
        AgentsConfig config = AgentsConfig.read(yaml(
                "agents:\n  token: k\n  text: OpenAI/GPT-5\n  embeddings: openai/text-embedding-3-small\n"));

        assertEquals("openai/gpt-5", config.model());
        assertEquals("openai/gpt-5", config.model(AgentsConfig.Modality.TEXT));
        assertEquals("openai/text-embedding-3-small", config.model(AgentsConfig.Modality.EMBEDDINGS));
        assertEquals(AgentsConfig.DEFAULT_MODEL, config.model(AgentsConfig.Modality.AUDIO));
        assertEquals(List.of("openai/gpt-5", "openrouter/free", "openai/text-embedding-3-small"), config.models());
    }

    @Test
    void textWinsOverTheLegacyModel() throws InvalidConfigurationException {
        assertEquals("a/text", AgentsConfig.read(yaml("agents:\n  model: a/old\n  text: a/text\n")).model());
        assertEquals("a/old", AgentsConfig.read(yaml("agents:\n  model: a/old\n")).model());
    }

    @Test
    void findsModalitiesByKey() {
        assertEquals(AgentsConfig.Modality.RERANK, AgentsConfig.Modality.fromKey(" Rerank "));
        assertEquals(null, AgentsConfig.Modality.fromKey("smell"));
    }
}
