package io.github.mcpaimon.mcagents.common.tool;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.common.client.ToolCall;
import io.github.mcpaimon.mcagents.tools.ToolAccess;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * The registered AI tools by name, and the one place a tool is run from. A
 * caller is only shown the tools it may use, and a tool it may not use is
 * refused when the AI asks for it anyway.
 */
public final class ToolRegistry {

    private final Map<String, AgentTool> tools = new ConcurrentHashMap<>();
    private final Logger logger;
    private final ToolAccess access;
    private final Consumer<AgentTool> onRegistered;

    /**
     * Creates an empty registry.
     *
     * @param logger       Where a replaced tool and a failed check are reported.
     * @param access       Decides who may use which tool.
     * @param onRegistered Told about every tool that registers.
     */
    public ToolRegistry(Logger logger, ToolAccess access, Consumer<AgentTool> onRegistered) {
        this.logger = logger;
        this.access = access;
        this.onRegistered = onRegistered;
    }

    /**
     * Adds a tool. It replaces a tool of the same name, so a plugin that was
     * reloaded leaves no stale tool behind.
     *
     * @param tool The tool.
     */
    public void register(AgentTool tool) {
        AgentTool replaced = this.tools.put(tool.getName(), tool);
        if (replaced != null) {
            this.logger.info("Tool '" + tool.getName() + "' was registered again; the new one replaces it.");
        }
        try {
            this.onRegistered.accept(tool);
        } catch (RuntimeException e) {
            this.logger.warning("Could not declare the permission of tool '" + tool.getName() + "': " + e.getMessage());
        }
    }

    /**
     * Finds a tool.
     *
     * @param name The tool name.
     * @return The tool, or empty when none has that name.
     */
    public Optional<AgentTool> find(String name) {
        return Optional.ofNullable(this.tools.get(name));
    }

    /** {@return a snapshot of every registered tool} */
    public List<AgentTool> all() {
        return List.copyOf(this.tools.values());
    }

    /**
     * Keeps the tools a caller may use, in their order.
     *
     * @param candidates The tools.
     * @param caller     Who the agent runs for.
     * @return The usable tools.
     */
    public List<AgentTool> usable(Collection<AgentTool> candidates, ToolCaller caller) {
        return candidates.stream().filter(tool -> canUse(caller, tool)).toList();
    }

    /**
     * Runs a tool the AI asked for.
     *
     * @param call    The tool name and arguments.
     * @param caller  Who the agent runs for.
     * @param offered The tools the AI was shown; they win over registered ones
     *                and need not be registered.
     * @return A future holding the result, or a text starting with {@code Error}
     *         the AI can act on. It never fails.
     */
    public CompletableFuture<String> execute(ToolCall call, ToolCaller caller, List<AgentTool> offered) {
        String name = call.toolName();
        AgentTool tool = offered.stream().filter(candidate -> candidate.getName().equals(name)).findFirst()
                .orElseGet(() -> this.tools.get(name));
        if (tool == null) {
            return CompletableFuture.completedFuture("Error: Unknown Tool '" + name + "'");
        }
        if (!canUse(caller, tool)) {
            return CompletableFuture.completedFuture("Error: Access Denied. Only server operators (OP) or players with the '"
                    + ToolAccess.permissionOf(tool) + "' permission can use the '" + name + "' tool.");
        }
        CompletableFuture<String> result;
        try {
            result = tool.execute(call.arguments(), caller);
        } catch (RuntimeException | LinkageError e) {
            result = CompletableFuture.failedFuture(e);
        }
        if (result == null) {
            result = CompletableFuture.completedFuture(null);
        }
        return result.handle((text, error) -> {
            if (error != null) {
                this.logger.warning("Tool '" + name + "' failed: " + ErrorText.of(error));
                return "Error: Tool '" + name + "' failed: " + ErrorText.of(error);
            }
            return text == null ? "Error: Tool '" + name + "' returned nothing." : text;
        });
    }

    /** A check that throws denies. */
    private boolean canUse(ToolCaller caller, AgentTool tool) {
        try {
            return this.access.canUse(caller, tool);
        } catch (RuntimeException e) {
            this.logger.warning("Tool access check failed for '" + tool.getName() + "': " + e.getMessage());
            return false;
        }
    }
}
