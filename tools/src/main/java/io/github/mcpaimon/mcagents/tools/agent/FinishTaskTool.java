package io.github.mcpaimon.mcagents.tools.agent;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.tools.AITool;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * The tool an agent calls when it has nothing left to do.
 *
 * <p>With {@code max_workflow_iterations: infinite} a workflow loops for as
 * long as it needs, so this call is what ends it. The workflow watches for it
 * by {@link #NAME}; running it only acknowledges the call.</p>
 */
public final class FinishTaskTool implements AITool {

    /**
     * The name this tool is called by.
     */
    public static final String NAME = "finish_task";

    /** {@inheritDoc} */
    @Override
    public String getName() {
        return NAME;
    }

    /** {@inheritDoc} */
    @Override
    public String getDescription() {
        return "Call this when the task is complete and nothing else needs to be done. It ends the workflow, and the answer is written from what has been gathered.";
    }

    /** {@inheritDoc} */
    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"reason\": { \"type\": \"string\", \"description\": \"Optional. Why the task is complete.\" }"
                + "  }"
                + "}";
    }

    /** {@inheritDoc} */
    @Override
    public List<String> getCategories() {
        return List.of("agents");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, AIAccount account) {
        return CompletableFuture.completedFuture("Task finished.");
    }

    /**
     * Tells whether a tool name is this tool's.
     *
     * @param toolName The name a call used.
     * @return True when the call is {@code finish_task}.
     */
    public static boolean isFinish(String toolName) {
        return NAME.equals(toolName);
    }
}
