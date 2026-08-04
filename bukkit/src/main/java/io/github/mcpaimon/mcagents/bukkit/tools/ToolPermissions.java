package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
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
     * Checks whether the executing account belongs to the server console.
     *
     * @param account The account executing the tool.
     * @return True when the account type is console.
     */
    static boolean isConsole(AIAccount account) {
        return account.accountType() != null && account.accountType().equalsIgnoreCase("console");
    }

    /**
     * Requires the caller to be the console or an online OP player.
     *
     * @param account The account executing the tool.
     * @param action  Short description of the attempted action for the error message.
     * @return An error message when access is denied, otherwise empty.
     */
    static Optional<String> requireOp(AIAccount account, String action) {
        if (isConsole(account)) {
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
        if (!sender.isOp()) {
            return Optional.of("Error: Access Denied. Only server operators (OP) can " + action + ".");
        }
        return Optional.empty();
    }

    /**
     * Requires OP status (or console) when the tool targets an account other
     * than the caller's own account.
     *
     * @param account    The account executing the tool.
     * @param targetType The account type the tool operates on.
     * @param targetUuid The account UUID the tool operates on.
     * @param action     Short description of the attempted action for the error message.
     * @return An error message when access is denied, otherwise empty.
     */
    static Optional<String> requireTargetAccess(AIAccount account, String targetType, String targetUuid, String action) {
        boolean self = targetType != null && targetUuid != null
                && targetType.equalsIgnoreCase(account.accountType())
                && targetUuid.equalsIgnoreCase(account.accountUuid());
        if (self) {
            return Optional.empty();
        }
        return requireOp(account, action);
    }
}
