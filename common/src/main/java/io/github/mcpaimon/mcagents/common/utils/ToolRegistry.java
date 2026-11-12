package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.tools.ToolAccess;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * The in-memory registry of AI tools, and the one place a tool is run from.
 *
 * <p>Every built-in tool and every tool an extension contributes lands here,
 * keyed by name. Holding the lookup and the execution together is what lets the
 * workflow ask for a tool by the name the AI produced without knowing where it
 * came from.</p>
 *
 * <p>It also holds the {@link ToolAccess} policy, because both of its jobs
 * depend on it: a caller is only shown the tools it may use, and a tool it may
 * not use is refused when the AI asks for it anyway.</p>
 *
 * <p><strong>Internal.</strong> This package sits behind
 * {@link io.github.mcpaimon.mcagents.common.MCAgentsProvider}: it is public only
 * because the provider lives in the parent package, and no module outside
 * {@code common} may name it. That boundary is enforced by
 * {@code ArchitectureBoundaryTest}, the same way the storage backends and the
 * workflow client are kept out of reach.</p>
 */
public final class ToolRegistry {

    /**
     * A thread-safe map storing registered AI tools by their names.
     */
    private final Map<String, AITool> tools = new ConcurrentHashMap<>();

    /**
     * The plugin logger, used to report a duplicate registration.
     */
    private final Logger logger;

    /**
     * Decides which tools an account may be offered and may run.
     */
    private volatile ToolAccess access = ToolAccess.ALLOW_ALL;

    /**
     * Told about every tool that registers, so the platform can declare its node.
     */
    private volatile Consumer<AITool> registrationListener = tool -> { };

    /**
     * Builds an empty registry.
     *
     * @param logger The plugin logger used to report a duplicate registration.
     */
    public ToolRegistry(Logger logger) {
        this.logger = logger;
    }

    /**
     * Registers a tool under its own name.
     *
     * <p>A name already taken is kept: the first registration wins, so a later
     * plugin cannot quietly replace a tool the AI is already using.</p>
     *
     * @param tool The tool to register.
     */
    public void register(AITool tool) {
        String toolName = tool.getName();

        if (this.tools.containsKey(toolName)) {
            this.logger.warning("Registration skipped: tool '" + toolName + "' is already registered.");
            return;
        }

        this.tools.put(toolName, tool);
        notifyRegistered(tool);
    }

    /**
     * Installs the policy that decides who may use which tool.
     *
     * @param access The policy; {@code null} restores {@link ToolAccess#ALLOW_ALL}.
     */
    public void setAccess(ToolAccess access) {
        this.access = (access == null) ? ToolAccess.ALLOW_ALL : access;
    }

    /**
     * Sets the listener told about every registered tool, and tells it about
     * the tools that registered before it was set.
     *
     * @param listener The listener; {@code null} removes it.
     */
    public void setRegistrationListener(Consumer<AITool> listener) {
        this.registrationListener = (listener == null) ? tool -> { } : listener;
        for (AITool tool : all()) {
            notifyRegistered(tool);
        }
    }

    /**
     * Reports whether an account may use a tool. A policy that throws denies.
     *
     * @param account The account the request runs for.
     * @param tool    The tool.
     * @return True when the tool may be offered to and run for the account.
     */
    public boolean canUse(AIAccount account, AITool tool) {
        try {
            return this.access.canUse(account, tool);
        } catch (RuntimeException e) {
            this.logger.warning("Tool access check failed for '" + tool.getName() + "': " + e.getMessage());
            return false;
        }
    }

    /**
     * Keeps only the tools an account may use, in their original order.
     *
     * @param tools   The candidate tools; may be null.
     * @param account The account the request runs for.
     * @return The usable tools.
     */
    public List<AITool> usable(List<AITool> tools, AIAccount account) {
        List<AITool> usable = new ArrayList<>();
        if (tools == null) {
            return usable;
        }
        for (AITool tool : tools) {
            if (tool != null && canUse(account, tool)) {
                usable.add(tool);
            }
        }
        return usable;
    }

    /**
     * Lists the registered tools an account may use.
     *
     * @param account The account the request runs for.
     * @return A snapshot of the usable tools.
     */
    public List<AITool> available(AIAccount account) {
        return usable(all(), account);
    }

    /**
     * Tells the listener about one tool, without letting it break registration.
     *
     * @param tool The tool that registered.
     */
    private void notifyRegistered(AITool tool) {
        try {
            this.registrationListener.accept(tool);
        } catch (RuntimeException e) {
            this.logger.warning("Could not declare the permission of tool '" + tool.getName() + "': " + e.getMessage());
        }
    }

    /**
     * Looks a registered tool up by name.
     *
     * @param toolName The name of the tool.
     * @return The registered tool, or {@code null} when no tool carries that name.
     */
    public AITool get(String toolName) {
        return this.tools.get(toolName);
    }

    /**
     * Lists every registered tool.
     *
     * @return A snapshot of the tools, unaffected by later registrations.
     */
    public List<AITool> all() {
        return new ArrayList<>(this.tools.values());
    }

    /**
     * Runs a registered tool.
     *
     * @param toolName  The name of the tool to execute.
     * @param arguments The arguments to pass to the tool.
     * @param account   The account initiating the tool execution.
     * @return A future completing with the tool's result, or an error string when it is unknown.
     */
    public CompletableFuture<String> execute(String toolName, Map<String, Object> arguments, AIAccount account) {
        return execute(toolName, arguments, account, Map.of());
    }

    /**
     * Runs a tool, resolving it from a caller-provided lookup first and falling
     * back to the registered tools.
     *
     * <p>The lookup is what lets a tool-restricted prompt run tools that were
     * never registered — the case the automated tester relies on to exercise
     * another plugin's tools in isolation.</p>
     *
     * @param toolName   The name of the tool to execute.
     * @param arguments  The arguments to pass to the tool.
     * @param account    The account initiating the tool execution.
     * @param toolLookup Explicitly provided tools, keyed by name; may be empty.
     * @return A future completing with the tool's result, or an error string when it is
     *         unknown or the account may not use it.
     */
    public CompletableFuture<String> execute(String toolName, Map<String, Object> arguments, AIAccount account, Map<String, AITool> toolLookup) {
        AITool tool = toolLookup.get(toolName);
        if (tool == null) {
            tool = this.tools.get(toolName);
        }
        if (tool == null) {
            return CompletableFuture.completedFuture("Error: Unknown Tool '" + toolName + "'");
        }
        if (!canUse(account, tool)) {
            return CompletableFuture.completedFuture("Error: Access Denied. Only server operators (OP) or players with the '"
                    + ToolAccess.permissionOf(tool) + "' permission can use the '" + toolName + "' tool.");
        }
        return tool.execute(arguments, account);
    }
}
