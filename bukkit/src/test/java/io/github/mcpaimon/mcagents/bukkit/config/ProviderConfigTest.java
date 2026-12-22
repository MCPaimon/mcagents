package io.github.mcpaimon.mcagents.bukkit.config;

import io.github.mcengine.mclibs.api.agent.Modality;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** What {@code config.yml} turns into, with a default for everything missing or unusable. */
class ProviderConfigTest {

    private static ProviderSettings read(String yaml) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return ProviderConfig.read(config);
    }

    @Test
    void anEmptyFileUsesTheDefaults() throws InvalidConfigurationException {
        ProviderSettings settings = read("enable: true\n");
        assertEquals("", settings.serverKey());
        assertEquals(ProviderSettings.DEFAULT_URL, settings.url());
        assertEquals(ProviderConfig.DEFAULT_ITERATIONS, settings.maxIterations());
        assertEquals(ProviderConfig.DEFAULT_WORKER_TIMEOUT, settings.workerTimeoutSeconds());
        for (Modality modality : Modality.values()) {
            assertEquals("openrouter/free", settings.model(modality));
        }
    }

    @Test
    void theShippedPlaceholderMeansNoKey() throws InvalidConfigurationException {
        assertEquals("", read("agents:\n  token: openrouter_api_key\n").serverKey());
    }

    @Test
    void configuredValuesAreUsed() throws InvalidConfigurationException {
        ProviderSettings settings = read(
                "agents:\n  token: ' sk-or-123 '\n  text: OpenAI/GPT-5\n  embeddings: openai/text-embedding-3-small\n");
        assertEquals("sk-or-123", settings.serverKey());
        assertEquals("openai/gpt-5", settings.model(Modality.TEXT));
        assertEquals("openai/text-embedding-3-small", settings.model(Modality.EMBEDDINGS));
        assertEquals("openrouter/free", settings.model(Modality.AUDIO));
    }

    @Test
    void readsTheIterationLimit() throws InvalidConfigurationException {
        assertEquals(8, read("max_workflow_iterations: 8\n").maxIterations());
        assertEquals(Integer.MAX_VALUE, read("max_workflow_iterations: Infinite\n").maxIterations());
        assertEquals(ProviderConfig.DEFAULT_ITERATIONS, read("max_workflow_iterations: 0\n").maxIterations());
        assertEquals(ProviderConfig.DEFAULT_ITERATIONS, read("max_workflow_iterations: lots\n").maxIterations());
    }

    @Test
    void readsTheWorkerTimeout() throws InvalidConfigurationException {
        assertEquals(30, read("worker_timeout: 30\n").workerTimeoutSeconds());
        assertEquals(0, read("worker_timeout: -5\n").workerTimeoutSeconds());
    }
}
