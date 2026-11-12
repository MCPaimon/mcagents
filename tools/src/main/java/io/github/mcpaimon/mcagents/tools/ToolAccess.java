package io.github.mcpaimon.mcagents.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;

/**
 * Decides whether an account may use a tool.
 *
 * <p>MCAgents asks this before it offers a tool to the AI and again before it
 * runs one, so a player's request only carries the tool definitions that
 * player is allowed to call and never spends tokens on the rest. The platform
 * layer supplies the real check; this module only defines the question, so it
 * stays free of platform types.</p>
 */
@FunctionalInterface
public interface ToolAccess {

    /**
     * The prefix of the node a tool gets when it does not name one itself.
     */
    String DEFAULT_PERMISSION_PREFIX = "mcpaimon.mcagents.tool.";

    /**
     * Lets every account use every tool; the policy until a platform installs one.
     */
    ToolAccess ALLOW_ALL = (account, tool) -> true;

    /**
     * Reports whether the account may use the tool.
     *
     * @param account The account the request runs for.
     * @param tool    The tool being offered or run.
     * @return True when the tool may be offered to and run for this account.
     */
    boolean canUse(AIAccount account, AITool tool);

    /**
     * Gets the node that grants a tool, tolerating tools that cannot answer.
     *
     * <p>A tool built by an add-on as a reflective proxy of an older
     * {@link AITool} does not know {@link AITool#getPermission()} and throws;
     * a blank answer is treated the same way. Both fall back to
     * {@link #defaultPermission(String)}.</p>
     *
     * @param tool The tool.
     * @return The node, never blank.
     */
    static String permissionOf(AITool tool) {
        String permission = null;
        try {
            permission = tool.getPermission();
        } catch (RuntimeException ignored) {
            // An older proxy without getPermission(); use the derived node below.
        }
        return (permission == null || permission.isBlank()) ? defaultPermission(tool.getName()) : permission.trim();
    }

    /**
     * Builds the node a tool gets when it does not name one.
     *
     * @param toolName The tool's name.
     * @return {@value #DEFAULT_PERMISSION_PREFIX} followed by the tool name.
     */
    static String defaultPermission(String toolName) {
        return DEFAULT_PERMISSION_PREFIX + toolName;
    }
}
