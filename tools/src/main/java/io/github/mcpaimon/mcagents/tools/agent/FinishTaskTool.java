package io.github.mcpaimon.mcagents.tools.agent;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.tools.ToolAccess;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * The tool an agent calls when it has nothing left to do.
 *
 * <p>A player who allows unlimited iterations lets a workflow loop for as
 * long as it needs, so this call is what ends it. The workflow watches for it
 * by {@link #NAME}; running it only acknowledges the call.</p>
 */
public final class FinishTaskTool implements AgentTool {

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
        return "Stops the work. Call it as soon as nothing is left to do: when what was gathered answers the request, or when "
                + "no other tool can help. Every further round spends tokens of the person. The answer is written after it.";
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
    public String getPermission() {
        return ToolAccess.defaultPermission(NAME);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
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
