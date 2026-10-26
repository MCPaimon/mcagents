package io.github.mcpaimon.mcagents.bukkit.config;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves how {@code max_workflow_iterations} is read, including
 * {@code infinite}.
 */
class WorkflowConfigTest {

    private static WorkflowConfig read(String yaml) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return WorkflowConfig.read(config);
    }

    @Test
    void readsANumber() throws InvalidConfigurationException {
        WorkflowConfig config = read("max_workflow_iterations: 8\n");

        assertEquals(8, config.maxIterations());
        assertFalse(config.infinite());
    }

    @Test
    void readsInfiniteInAnyCase() throws InvalidConfigurationException {
        WorkflowConfig config = read("max_workflow_iterations: Infinite\n");

        assertEquals(Integer.MAX_VALUE, config.maxIterations());
        assertTrue(config.infinite());
    }

    @Test
    void fallsBackOnAMissingOrUnusableValue() throws InvalidConfigurationException {
        assertEquals(WorkflowConfig.DEFAULT_ITERATIONS, read("enable: true\n").maxIterations());
        assertEquals(WorkflowConfig.DEFAULT_ITERATIONS, read("max_workflow_iterations: 0\n").maxIterations());
        assertEquals(WorkflowConfig.DEFAULT_ITERATIONS, read("max_workflow_iterations: lots\n").maxIterations());
    }

    @Test
    void readsTheWorkerTimeout() throws InvalidConfigurationException {
        assertEquals(30, read("worker_timeout: 30\n").workerTimeoutSeconds());
        assertEquals(WorkflowConfig.DEFAULT_WORKER_TIMEOUT, read("enable: true\n").workerTimeoutSeconds());
        assertEquals(0, read("worker_timeout: -5\n").workerTimeoutSeconds());
    }
}
