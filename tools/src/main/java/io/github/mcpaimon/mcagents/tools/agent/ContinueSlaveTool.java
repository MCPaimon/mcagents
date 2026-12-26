package io.github.mcpaimon.mcagents.tools.agent;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcpaimon.mcagents.tools.ToolAccess;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * The tool a master gives an existing slave more work with, for example what the slave
 * found outside its scope. The slave keeps what it already knows.
 */
public final class ContinueSlaveTool implements AgentTool {

    /** The name this tool is called by. */
    public static final String NAME = "continue_slave";

    private final SlaveContinuer continuer;

    /**
     * Builds the tool for one master.
     *
     * @param continuer Gives the slave the work.
     */
    public ContinueSlaveTool(SlaveContinuer continuer) {
        this.continuer = continuer;
    }

    /** {@inheritDoc} */
    @Override
    public String getName() {
        return NAME;
    }

    /** {@inheritDoc} */
    @Override
    public String getDescription() {
        return "Gives a slave you already spawned more to do, and a wider scope for it. Use it when the slave reported "
                + "something outside its scope and is the best one to do it, because it keeps what it already knows.";
    }

    /** {@inheritDoc} */
    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"" + SpawnSlaveTool.AGENT_ID + "\": { \"type\": \"string\", \"description\": \"The id of the slave.\" },"
                + "    \"" + SpawnSlaveTool.SCOPE + "\": { \"type\": \"string\", \"description\": \"Everything the slave may work on from now on. It never overlaps with the scope of another slave.\" },"
                + "    \"" + SpawnSlaveTool.TASK + "\": { \"type\": \"string\", \"description\": \"What the slave has to do as well.\" }"
                + "  },"
                + "  \"required\": [\"" + SpawnSlaveTool.AGENT_ID + "\", \"" + SpawnSlaveTool.SCOPE + "\", \"" + SpawnSlaveTool.TASK + "\"]"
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
        String agentId = ToolArguments.text(arguments, SpawnSlaveTool.AGENT_ID);
        String scope = ToolArguments.text(arguments, SpawnSlaveTool.SCOPE);
        String task = ToolArguments.text(arguments, SpawnSlaveTool.TASK);
        return CompletableFuture.completedFuture(agentId.isEmpty() || scope.isEmpty() || task.isEmpty()
                ? "Error: continue_slave needs '" + SpawnSlaveTool.AGENT_ID + "', '" + SpawnSlaveTool.SCOPE + "' and '"
                        + SpawnSlaveTool.TASK + "'."
                : this.continuer.goOn(agentId, scope, task));
    }
}
