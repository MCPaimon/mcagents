package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.tools.AITool;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * The in-memory registry of AI tools, and the one place a tool is run from.
 *
 * <p>Every built-in tool and every tool an extension contributes lands here,
 * keyed by name. Holding the lookup and the execution together is what lets the
 * workflow ask for a tool by the name the AI produced without knowing where it
 * came from.</p>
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
     * @return A future completing with the tool's result, or an error string when it is unknown.
     */
    public CompletableFuture<String> execute(String toolName, Map<String, Object> arguments, AIAccount account, Map<String, AITool> toolLookup) {
        AITool tool = toolLookup.get(toolName);
        if (tool == null) {
            tool = this.tools.get(toolName);
        }
        if (tool == null) {
            return CompletableFuture.completedFuture("Error: Unknown Tool '" + toolName + "'");
        }
        return tool.execute(arguments, account);
    }
}
