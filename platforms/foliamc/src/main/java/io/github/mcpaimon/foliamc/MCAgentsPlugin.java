package io.github.mcpaimon.foliamc;

import io.github.mcengine.mcextension.api.HostContext;
import io.github.mcengine.mcextension.common.MCExtensionManager;
import io.github.mcengine.mcextension.foliamc.commands.MCExtensionCommand;
import io.github.mcengine.mcextension.foliamc.context.FoliaHostContext;
import io.github.mcengine.mcextension.foliamc.tabcompleters.MCExtensionTabCompleter;
import io.github.mcpaimon.bukkit.AbstractMCAgentsPlugin;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;

import java.util.concurrent.Executor;

/**
 * FoliaMC entry point.
 *
 * <p>Supplies Folia's global async scheduler and the Folia extension host
 * context, and inherits the whole enable and disable lifecycle from
 * {@link AbstractMCAgentsPlugin}.</p>
 *
 * <p>Folia has no single main thread, so {@code Bukkit.getScheduler()} does not
 * exist there. Supplying the executor from here is what lets the shared
 * bootstrap stay scheduler agnostic.</p>
 */
public class MCAgentsPlugin extends AbstractMCAgentsPlugin {

    /**
     * The manager loading and unloading extensions; null until the plugin has
     * enabled.
     */
    private MCExtensionManager extensionManager;

    /**
     * The Folia host context extensions run against; null until the plugin has
     * enabled.
     */
    private HostContext hostContext;

    /**
     * {@inheritDoc}
     *
     * <p>Runs work on Folia's global async scheduler, which is region
     * independent and therefore safe to call from anywhere.</p>
     */
    @Override
    protected Executor createAsyncExecutor() {
        return command -> Bukkit.getAsyncScheduler().runNow(this, task -> command.run());
    }

    /** {@inheritDoc} */
    @Override
    protected void enableExtensions(Executor executor) {
        this.hostContext = new FoliaHostContext(this);
        this.extensionManager = new MCExtensionManager(-1, "foliamc");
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
