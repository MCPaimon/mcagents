package io.github.mcpaimon.mcagents.common.workflow;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.client.ModelAccess;

import java.util.List;

/**
 * One prompt to answer.
 *
 * @param access What the AI calls run on.
 * @param caller Whose request it is; its permissions decide the tools.
 * @param prompt The prompt.
 * @param tools  The only tools that may be used; null to choose from every registered one.
 */
record AgentTask(ModelAccess access, ToolCaller caller, String prompt, List<AgentTool> tools) {
}
