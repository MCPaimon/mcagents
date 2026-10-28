package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Optional;
import java.util.UUID;

/**
 * Shared manual permission checks for the built-in tools.
 * Every check fails closed: when the caller cannot be resolved or verified
 * in game, access is denied instead of silently allowed.
 */
final class ToolPermissions {

    /**
     * Prevents instantiation: this class is a holder of static permission checks.
     */
    private ToolPermissions() {
    }

    /**
     * Checks whether the tool is being executed for the server itself.
     *
     * <p>That covers the console and every administrative action a plugin runs
     * on the server's behalf, all of which share the {@code server} caller type
     * and spend the configured server key.</p>
     *
     * @param account The account executing the tool.
     * @return True when the caller type is the server.
     */
    static boolean isServer(AIAccount account) {
        return account.accountType() != null
                && account.accountType().equalsIgnoreCase(MCAgentsProvider.CALLER_TYPE_SERVER);
    }

    /**
     * Requires the caller to be the server, an online operator, or an online
     * player holding the given node.
     *
     * <p>The order follows the tool workflow in {@code TOOL_CREATOR.md}: check
     * whether the player is an operator, then whether they hold the node, and
     * deny otherwise. The nodes default to {@code op}, so granting one is how a
     * server opens the action to a player who is not an operator.</p>
     *
     * @param account    The account executing the tool.
     * @param permission The node that grants the action to a non-operator.
     * @param action     Short description of the attempted action for the error message.
     * @return An error message when access is denied, otherwise empty.
     */
    static Optional<String> requireOp(AIAccount account, String permission, String action) {
        if (isServer(account)) {
            return Optional.empty();
        }

        Player sender = null;
        try {
            sender = Bukkit.getPlayer(UUID.fromString(account.accountUuid()));
        } catch (IllegalArgumentException ignored) {
            // Not a player UUID; fall through to the fail closed branch below.
        }

        if (sender == null) {
            return Optional.of("Error: Access Denied. The sender could not be verified in game, so it is not allowed to " + action + ".");
        }
        if (!sender.isOp() && !sender.hasPermission(permission)) {
            return Optional.of("Error: Access Denied. Only server operators (OP) or players with the '"
                    + permission + "' permission can " + action + ".");
        }
        return Optional.empty();
    }

    /**
     * Requires OP status, the given node, or the server when the tool targets an
     * account other than the caller's own account.
     *
     * @param account    The account executing the tool.
     * @param targetType The account type the tool operates on.
     * @param targetUuid The account UUID the tool operates on.
     * @param permission The node that grants the action to a non-operator.
     * @param action     Short description of the attempted action for the error message.
     * @return An error message when access is denied, otherwise empty.
     */
    static Optional<String> requireTargetAccess(AIAccount account, String targetType, String targetUuid,
                                                String permission, String action) {
        boolean self = targetType != null && targetUuid != null
                && targetType.equalsIgnoreCase(account.accountType())
                && targetUuid.equalsIgnoreCase(account.accountUuid());
        if (self) {
            return Optional.empty();
        }
        return requireOp(account, permission, action);
    }
}
