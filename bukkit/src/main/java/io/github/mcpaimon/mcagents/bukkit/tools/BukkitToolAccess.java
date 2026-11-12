package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.tools.ToolAccess;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;

import java.util.UUID;

/**
 * The Bukkit answer to "may this account use this tool?".
 *
 * <p>MCAgents asks it before a tool is offered to the AI and again before the
 * tool runs, so a player's request only carries the tools that player may call.
 * The order is the one {@code TOOL_CREATOR.md} prescribes: check whether the
 * player is an operator, then whether they hold the tool's node, and deny
 * otherwise.</p>
 *
 * <ul>
 *   <li>The {@code server} caller — the console and plugin actions on the
 *       server's behalf — may use every tool.</li>
 *   <li>An online player may use a tool when they are OP or hold its node.</li>
 *   <li>Anyone else (an offline player, or a caller type with no player behind
 *       it) only gets tools whose node is registered with {@code default: true}:
 *       there is nobody to check, so only what every player has is safe.</li>
 * </ul>
 */
public final class BukkitToolAccess implements ToolAccess {

    /** {@inheritDoc} */
    @Override
    public boolean canUse(AIAccount account, AITool tool) {
        if (account == null || tool == null) {
            return false;
        }
        if (MCAgentsProvider.CALLER_TYPE_SERVER.equalsIgnoreCase(account.accountType())) {
            return true;
        }
        String node = ToolAccess.permissionOf(tool);
        Player player = onlinePlayer(account);
        if (player != null) {
            return player.isOp() || player.hasPermission(node);
        }
        Permission declared = Bukkit.getPluginManager().getPermission(node);
        return declared != null && declared.getDefault() == PermissionDefault.TRUE;
    }

    /**
     * Finds the online player a player account belongs to.
     *
     * @param account The account.
     * @return The player, or null when the account is not an online player.
     */
    private static Player onlinePlayer(AIAccount account) {
        if (!MCAgentsProvider.CALLER_TYPE_PLAYER.equalsIgnoreCase(account.accountType()) || account.accountUuid() == null) {
            return null;
        }
        try {
            return Bukkit.getPlayer(UUID.fromString(account.accountUuid()));
        } catch (IllegalArgumentException notAUuid) {
            return null;
        }
    }
}
