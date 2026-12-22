package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.bukkit.event.TokenActionEvent;
import io.github.mcpaimon.mcagents.tools.ToolAccess;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * What the tools around API keys share: they act on the caller's own account
 * unless arguments name another, which needs the admin node, and they fire an
 * event another plugin can cancel.
 */
abstract class TokenTool implements AgentTool {

    private final String action;

    /**
     * Creates the tool.
     *
     * @param action What it does to keys, for the denial: "set", "view".
     */
    TokenTool(String action) {
        this.action = action;
    }

    @Override
    public final List<String> getCategories() {
        return List.of("account_management");
    }

    @Override
    public final String getPermission() {
        return ToolAccess.defaultPermission(getName());
    }

    @Override
    public final CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
        Optional<String> missing = missingArgument(arguments);
        if (missing.isPresent()) {
            return CompletableFuture.completedFuture("Error: '" + missing.get() + "' parameter is missing.");
        }
        String type = ToolArguments.text(arguments, "targetAccountType");
        String uuid = ToolArguments.text(arguments, "targetAccountUuid");
        ToolCaller target = new ToolCaller(type.isEmpty() ? caller.accountType() : type,
                uuid.isEmpty() ? caller.accountUuid() : uuid);
        if (!isSame(caller, target)) {
            Optional<String> denial = AdminAccess.denial(caller, Permissions.ADMIN_TOKEN,
                    this.action + " tokens for other accounts");
            if (denial.isPresent()) {
                return CompletableFuture.completedFuture(denial.get());
            }
        }
        TokenActionEvent event = event(caller, target, arguments);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return CompletableFuture.completedFuture("Error: " + event.getCancelReason());
        }
        return run(caller, target, arguments);
    }

    /** {@return the name of a required argument that is missing} */
    Optional<String> missingArgument(Map<String, Object> arguments) {
        return Optional.empty();
    }

    abstract TokenActionEvent event(ToolCaller caller, ToolCaller target, Map<String, Object> arguments);

    abstract CompletableFuture<String> run(ToolCaller caller, ToolCaller target, Map<String, Object> arguments);

    private static boolean isSame(ToolCaller caller, ToolCaller target) {
        return target.accountType() != null && target.accountUuid() != null
                && target.accountType().equalsIgnoreCase(caller.accountType())
                && target.accountUuid().equalsIgnoreCase(caller.accountUuid());
    }
}
