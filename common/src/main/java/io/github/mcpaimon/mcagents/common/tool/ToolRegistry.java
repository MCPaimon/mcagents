package io.github.mcpaimon.mcagents.common.tool;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.common.Workers;
import io.github.mcpaimon.mcagents.common.client.ToolCall;
import io.github.mcpaimon.mcagents.tools.ToolAccess;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * The registered AI tools by name, and the one place a tool is run from. A
 * caller is only shown the tools it may use, and a tool it may not use is
 * refused when the AI asks for it anyway.
 */
public final class ToolRegistry {

    /** The category of the read-only tools that every conversation gets. */
    public static final String GENERAL = "general";

    private final Map<String, AgentTool> tools = new ConcurrentHashMap<>();
    private final Logger logger;
    private final ToolAccess access;
    private final Consumer<AgentTool> onRegistered;
    private final ToolConfirmations confirmations;

    /**
     * Creates an empty registry.
     *
     * @param logger       Where a replaced tool and a failed check are reported.
     * @param access       Decides who may use which tool.
     * @param onRegistered Told about every tool that registers.
     * @param confirmations Keeps the calls a person has to confirm.
     */
    public ToolRegistry(Logger logger, ToolAccess access, Consumer<AgentTool> onRegistered,
                        ToolConfirmations confirmations) {
        this.logger = logger;
        this.access = access;
        this.onRegistered = onRegistered;
        this.confirmations = confirmations;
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

    /** {@return a snapshot of the registered tools of one category} */
    public List<AgentTool> ofCategory(String category) {
        return this.tools.values().stream()
                .filter(tool -> tool.getCategories() != null && tool.getCategories().contains(category)).toList();
    }

    /**
     * Adds the {@link #GENERAL} tools to the tools of a request that names its own.
     *
     * @param chosen The tools of the request; null and empty stay as they are.
     * @return The tools the request gets.
     */
    public List<AgentTool> withGeneral(List<AgentTool> chosen) {
        if (chosen == null || chosen.isEmpty()) {
            return chosen;
        }
        List<AgentTool> all = new ArrayList<>(chosen);
        ofCategory(GENERAL).stream()
                .filter(tool -> chosen.stream().noneMatch(named -> named.getName().equals(tool.getName())))
                .forEach(all::add);
        return List.copyOf(all);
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
     * Runs a tool the AI asked for, after its caller confirmed it when their mode asks for that.
     *
     * @param call    The tool name and arguments.
     * @param caller  Who the agent runs for.
     * @param mode    How often the caller is asked.
     * @param offered The tools the AI was shown; they win over registered ones
     *                and need not be registered.
     * @return A future holding the result, or a text starting with {@code Error}
     *         the AI can act on. It never fails.
     */
    public CompletableFuture<String> execute(ToolCall call, ToolCaller caller, AgentMode mode,
                                             List<AgentTool> offered) {
        AgentTool tool = named(call.toolName(), offered);
        if (tool == null) {
            return CompletableFuture.completedFuture("Error: Unknown Tool '" + call.toolName() + "'");
        }
        if (!canUse(caller, tool)) {
            return denied(tool);
        }
        if (mode.asks(tool)) {
            return this.confirmations.request(caller, tool, call.arguments());
        }
        return run(tool, call.arguments(), caller);
    }

    /**
     * Tells whether a call changes something, which is what a tool a person confirms does.
     *
     * @param call    The tool name and arguments.
     * @param offered The tools the AI was shown.
     * @return False for a tool that only reads, and for one that does not exist.
     */
    public boolean changes(ToolCall call, List<AgentTool> offered) {
        AgentTool tool = named(call.toolName(), offered);
        return tool != null && tool.needsConfirmation();
    }

    private AgentTool named(String name, List<AgentTool> offered) {
        return offered.stream().filter(candidate -> candidate.getName().equals(name)).findFirst()
                .orElseGet(() -> this.tools.get(name));
    }

    /**
     * Runs a call that waited for its caller. The permission is checked again.
     *
     * @param caller Who typed the code.
     * @param code   The code the caller was shown.
     * @return A future holding the result, or a text starting with {@code Error}. It never fails.
     */
    public CompletableFuture<String> confirm(ToolCaller caller, String code) {
        return this.confirmations.take(caller, code).map(call -> (canUse(caller, call.tool())
                // The command that confirms runs on a game thread, where no tool may work.
                ? CompletableFuture.supplyAsync(() -> run(call.tool(), call.arguments(), caller), Workers.POOL)
                        .thenCompose(Function.identity())
                : denied(call.tool())).thenApply(text -> {
                    this.confirmations.record("confirmed", caller, call.tool(), text.startsWith("Error") ? "failed" : "ran");
                    return call.answerAi(text);
                }))
                .orElseGet(() -> CompletableFuture.completedFuture(
                        "Error: No call of yours waits under this code. It may be older than 2 minutes."));
    }

    /**
     * Drops a call that waits for its caller, and tells the AI.
     *
     * @param caller Who typed the code.
     * @param code   The code the caller was shown.
     * @return False when no call of the caller waits under the code.
     */
    public boolean refuse(ToolCaller caller, String code) {
        return this.confirmations.take(caller, code).map(call -> {
            this.confirmations.record("denied", caller, call.tool(), null);
            return call.answerAi("Error: The person refused this call of '" + call.tool().getName() + "'. Do not call it again.");
        }).isPresent();
    }

    private static CompletableFuture<String> denied(AgentTool tool) {
        return CompletableFuture.completedFuture("Error: Access Denied. Only server operators (OP) or players with the '"
                + ToolAccess.permissionOf(tool) + "' permission can use the '" + tool.getName() + "' tool.");
    }

    private CompletableFuture<String> run(AgentTool tool, Map<String, Object> arguments, ToolCaller caller) {
        String name = tool.getName();
        CompletableFuture<String> result;
        try {
            result = tool.execute(arguments, caller);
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
