package io.github.mcpaimon.papermc;

import io.github.mcengine.mcextension.api.HostContext;
import io.github.mcengine.mcextension.common.MCExtensionManager;
import io.github.mcengine.mcextension.papermc.commands.MCExtensionCommand;
import io.github.mcengine.mcextension.papermc.context.PaperHostContext;
import io.github.mcengine.mcextension.papermc.tabcompleters.MCExtensionTabCompleter;
import io.github.mcpaimon.bukkit.AbstractMCAgentsPlugin;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;

import java.util.concurrent.Executor;

/**
 * PaperMC entry point.
 *
 * <p>Supplies the classic Bukkit scheduler and the Paper extension host
 * context, and inherits the whole enable and disable lifecycle from
 * {@link AbstractMCAgentsPlugin}.</p>
 */
public class MCAgentsPlugin extends AbstractMCAgentsPlugin {

    /**
     * The manager loading and unloading extensions; null until the plugin has
     * enabled.
     */
    private MCExtensionManager extensionManager;

    /**
     * The Paper host context extensions run against; null until the plugin has
     * enabled.
     */
    private HostContext hostContext;

    /**
     * {@inheritDoc}
     *
     * <p>Runs work on the asynchronous Bukkit scheduler.</p>
     */
    @Override
    protected Executor createAsyncExecutor() {
        return command -> Bukkit.getScheduler().runTaskAsynchronously(this, command);
    }

    /** {@inheritDoc} */
    @Override
    protected void enableExtensions(Executor executor) {
        this.hostContext = new PaperHostContext(this);
        this.extensionManager = new MCExtensionManager(-1, "papermc");
        this.extensionManager.loadAllExtensions(this.hostContext, executor);

        PluginCommand extensionCommand = getCommand("mcaiextension");
        if (extensionCommand != null) {
            extensionCommand.setExecutor(new MCExtensionCommand(this.hostContext, this.extensionManager, executor));
            extensionCommand.setTabCompleter(new MCExtensionTabCompleter(this.extensionManager));
        } else {
            getLogger().warning("Command 'mcaiextension' is not defined in plugin.yml. Skipped command registration.");
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void disableExtensions(Executor executor) {
        if (this.extensionManager != null && this.hostContext != null) {
            this.extensionManager.disableAllExtensions(this.hostContext, executor);
        }
    }
}
