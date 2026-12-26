package io.github.mcpaimon.mcagents.common.workflow;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.FollowUps;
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
 * @param control The tools the agent talks to its master with. They need no permission.
 * @param maxIterations How many rounds it may take; a message that is added starts the count again.
 * @param followUps The messages added while the agent works.
 * @param stopped Whether nobody waits for the answer any more, so no call may follow.
 */
record AgentTask(ModelAccess access, ToolCaller caller, AgentMode mode, String prompt, List<AgentTool> tools,
                 List<AgentTool> control, int maxIterations, FollowUps followUps, BooleanSupplier stopped) {

    /** {@return whether to stop before the next AI call or tool} */
    boolean isStopped() {
        return this.stopped.getAsBoolean();
    }

    /** Adds messages to a prompt, so the next AI call sees them. */
    static String withMessages(String prompt, List<String> messages) {
        return messages.isEmpty() ? prompt
                : prompt + "\n\n--- Added while you worked, do this as well ---\n" + String.join("\n", messages);
    }
}
