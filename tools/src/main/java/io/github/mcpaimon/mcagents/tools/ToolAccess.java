package io.github.mcpaimon.mcagents.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;

/** Decides who may use a tool. */
@FunctionalInterface
public interface ToolAccess {

    /** The prefix of the permission a tool gets when it names none. */
    String DEFAULT_PERMISSION_PREFIX = "mcpaimon.mcagents.tool.";

    /**
     * Checks one caller and tool.
     *
     * @param caller Who the agent runs for.
     * @param tool   The tool.
     * @return True when the tool may be offered to and run for the caller.
     */
    boolean canUse(ToolCaller caller, AgentTool tool);

    /**
     * Finds the permission of a tool.
     *
     * @param tool The tool.
     * @return Its own permission, or the default one when it names none.
     */
    static String permissionOf(AgentTool tool) {
        String permission = tool.getPermission();
        return permission == null || permission.isBlank() ? defaultPermission(tool.getName()) : permission.trim();
    }

    /**
     * Builds the default permission of a tool.
     *
     * @param toolName The tool name.
     * @return The permission node.
     */
    static String defaultPermission(String toolName) {
        return DEFAULT_PERMISSION_PREFIX + toolName;
    }
}
