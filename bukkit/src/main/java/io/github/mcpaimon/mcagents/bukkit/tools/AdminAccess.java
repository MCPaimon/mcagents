package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Optional;

/** Checks what a tool does beyond the caller's own account. It denies when in doubt. */
final class AdminAccess {

    private AdminAccess() {
    }

    /**
     * Requires the server, an online OP or a holder of a node.
     *
     * @param caller     Who the AI acts for.
     * @param permission The node.
     * @param action     What is about to happen, for the denial.
     * @return The text the AI is told, or empty when it is allowed.
     */
    static Optional<String> denial(ToolCaller caller, String permission, String action) {
        if (caller.isServer()) {
            return Optional.empty();
        }
        Player player = caller.playerUuid().map(Bukkit::getPlayer).orElse(null);
        if (player == null) {
            return Optional.of("Error: Access Denied. The sender could not be verified in game, so it is not allowed to " + action + ".");
        }
        if (!player.isOp() && !player.hasPermission(permission)) {
            return Optional.of("Error: Access Denied. Only server operators (OP) or players with the '"
                    + permission + "' permission can " + action + ".");
        }
        return Optional.empty();
    }
}
