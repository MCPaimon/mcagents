package io.github.mcpaimon.mcagents.common.workflow;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.common.client.ModelAccess;

import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * One prompt to answer.
 *
 * @param access What the AI calls run on.
 * @param caller Whose request it is; its permissions decide the tools.
 * @param mode   How often the caller is asked before a tool runs.
 * @param prompt The prompt.
 * @param tools  The only tools that may be used; null to choose from every registered one.
 * @param stopped Whether nobody waits for the answer any more, so no call may follow.
 */
record AgentTask(ModelAccess access, ToolCaller caller, AgentMode mode, String prompt, List<AgentTool> tools,
                 BooleanSupplier stopped) {

    /** {@return whether to stop before the next AI call or tool} */
    boolean isStopped() {
        return this.stopped.getAsBoolean();
    }
}
