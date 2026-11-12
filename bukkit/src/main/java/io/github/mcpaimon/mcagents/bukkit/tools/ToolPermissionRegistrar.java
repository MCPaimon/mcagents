package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.tools.ToolAccess;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;

import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Declares the node of every registered tool that no plugin declared itself.
 *
 * <p>A plugin chooses who gets its tools by declaring their nodes in its
 * {@code plugin.yml}. A tool whose node nobody declared — one from an add-on
 * written before tools had nodes, or a script tool — is registered here with
 * {@code default: true}, so it stays available to players exactly as before
 * and a server can still take it away by denying the node. Without this,
 * Bukkit would treat the unknown node as operator-only and the tool would
 * silently disappear for every player.</p>
 */
public final class ToolPermissionRegistrar implements Consumer<AITool> {

    /**
     * Where nodes are looked up and registered.
     */
    private final PluginManager pluginManager;

    /**
     * The plugin logger, used to report a node that could not be registered.
     */
    private final Logger logger;

    /**
     * Builds the registrar.
     *
     * @param pluginManager Where nodes are looked up and registered.
     * @param logger        The plugin logger.
     */
    public ToolPermissionRegistrar(PluginManager pluginManager, Logger logger) {
        this.pluginManager = pluginManager;
        this.logger = logger;
    }

    /**
     * Registers the tool's node with {@code default: true} unless a plugin
     * already declared it.
     *
     * @param tool The tool that registered.
     */
    @Override
    public synchronized void accept(AITool tool) {
        String node = ToolAccess.permissionOf(tool);
        if (this.pluginManager.getPermission(node) != null) {
            return;
        }
        try {
            this.pluginManager.addPermission(new Permission(node,
                    "Lets the AI use the '" + tool.getName() + "' tool for you.", PermissionDefault.TRUE));
        } catch (IllegalArgumentException alreadyRegistered) {
            // Declared between the check and the add; the declaration wins.
        } catch (RuntimeException e) {
            this.logger.warning("Could not register permission '" + node + "' for tool '" + tool.getName() + "': " + e.getMessage());
        }
    }
}
