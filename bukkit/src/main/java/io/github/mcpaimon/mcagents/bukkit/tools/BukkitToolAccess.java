package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.tools.ToolAccess;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;

/**
 * Gates every tool by its permission node. The server may use every tool, an
 * online player those they are OP for or hold the node of, and any other
 * account only the tools everyone may use.
 */
public final class BukkitToolAccess implements ToolAccess {

    @Override
    public boolean canUse(ToolCaller caller, AgentTool tool) {
        if (caller.isServer()) {
            return true;
        }
        String node = ToolAccess.permissionOf(tool);
        Player player = caller.playerUuid().map(Bukkit::getPlayer).orElse(null);
        if (player != null) {
            return player.isOp() || player.hasPermission(node);
        }
        Permission declared = Bukkit.getPluginManager().getPermission(node);
        return declared != null && declared.getDefault() == PermissionDefault.TRUE;
    }

    /**
     * Declares the node of a tool unless a plugin did. The default node is for
     * everyone, so a tool that names none still works. A node somebody named is
     * for operators: naming it means that not everyone may use the tool.
     *
     * @param tool The tool that registered.
     */
    public void declare(AgentTool tool) {
        String node = ToolAccess.permissionOf(tool);
        if (Bukkit.getPluginManager().getPermission(node) == null) {
            Bukkit.getPluginManager().addPermission(new Permission(node,
                    "Lets the AI use the '" + tool.getName() + "' tool for you.",
                    defaultOf(tool)));
        }
    }

    static PermissionDefault defaultOf(AgentTool tool) {
        return ToolAccess.permissionOf(tool).equals(ToolAccess.defaultPermission(tool.getName()))
                ? PermissionDefault.TRUE : PermissionDefault.OP;
    }
}
