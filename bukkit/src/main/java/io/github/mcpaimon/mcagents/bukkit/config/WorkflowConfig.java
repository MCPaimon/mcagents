package io.github.mcpaimon.mcagents.bukkit.config;

import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Locale;

/**
 * The workflow settings of {@code config.yml}: how many rounds a manager and
 * its agents may loop.
 *
 * <pre>
 * max_workflow_iterations: 5        # or: infinite
 * </pre>
 *
 * <p>{@code infinite} lets them loop until they call {@code finish_task}. A
 * number below one, or anything that is neither a number nor
 * {@code infinite}, falls back to {@value #DEFAULT_ITERATIONS}.</p>
 *
 * @param maxIterations The iteration limit, {@link MCAgentsProvider#INFINITE_WORKFLOW_ITERATIONS}
 *                      when it is {@code infinite}.
 */
public record WorkflowConfig(int maxIterations) {

    /**
     * The key the iteration limit is read from.
     */
    public static final String ITERATIONS_PATH = "max_workflow_iterations";

    /**
     * The value that removes the iteration limit.
     */
    public static final String INFINITE = "infinite";

    /**
     * The limit used when none, or an unusable one, is set.
     */
    public static final int DEFAULT_ITERATIONS = 5;

    /**
     * Reads the workflow settings from a loaded configuration.
     *
     * @param config The root of {@code config.yml}.
     * @return The resolved settings.
     */
    public static WorkflowConfig read(ConfigurationSection config) {
        return new WorkflowConfig(parseIterations(config.getString(ITERATIONS_PATH)));
    }

    /**
     * Tells whether the manager and its agents loop until they finish.
     *
     * @return True when the limit is {@code infinite}.
     */
    public boolean infinite() {
        return this.maxIterations == MCAgentsProvider.INFINITE_WORKFLOW_ITERATIONS;
    }

    /**
     * Turns the configured value into an iteration limit.
     *
     * @param value The configured value; may be null.
     * @return The limit.
     */
    static int parseIterations(String value) {
        if (value == null || value.isBlank()) {
            return DEFAULT_ITERATIONS;
        }
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        if (trimmed.equals(INFINITE)) {
            return MCAgentsProvider.INFINITE_WORKFLOW_ITERATIONS;
        }
        try {
            int parsed = Integer.parseInt(trimmed);
            return (parsed < 1) ? DEFAULT_ITERATIONS : parsed;
        } catch (NumberFormatException e) {
            return DEFAULT_ITERATIONS;
        }
    }
}
