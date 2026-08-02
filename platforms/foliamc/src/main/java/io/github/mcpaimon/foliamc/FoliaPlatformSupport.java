package io.github.mcpaimon.foliamc;

import io.github.mcengine.mcextension.api.HostContext;
import io.github.mcengine.mcextension.common.MCExtensionManager;
import io.github.mcengine.mcextension.foliamc.commands.MCExtensionCommand;
import io.github.mcengine.mcextension.foliamc.context.FoliaHostContext;
import io.github.mcengine.mcextension.foliamc.tabcompleters.MCExtensionTabCompleter;
import io.github.mcpaimon.bukkit.platform.PlatformSupport;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.concurrent.Executor;

/**
 * FoliaMC scheduling and extension support.
 *
 * <p>Loads extensions against the Folia host context, and schedules on Folia's
 * regionised scheduler rather than the Bukkit one.</p>
 */
public class FoliaPlatformSupport implements PlatformSupport {

    /**
     * The platform id the extension manager loads extensions for.
     */
    private static final String PLATFORM_ID = "foliamc";

    /**
     * The manager loading and unloading extensions; null until
     * {@link #enableExtensions(JavaPlugin, Executor)} has run.
     */
    private MCExtensionManager extensionManager;

    /**
     * The host context extensions run against; null until
     * {@link #enableExtensions(JavaPlugin, Executor)} has run.
     */
    private HostContext hostContext;

    /**
     * {@inheritDoc}
     *
     * <p>Runs work on Folia's global async scheduler, which is region independent and therefore safe to call from anywhere. Folia has no single main thread, so Bukkit.getScheduler() does not exist there.</p>
     */
    @Override
    public Executor createAsyncExecutor(JavaPlugin plugin) {
        return command -> Bukkit.getAsyncScheduler().runNow(plugin, task -> command.run());
    }

    /** {@inheritDoc} */
    @Override
    public void enableExtensions(JavaPlugin plugin, Executor executor) {
        this.hostContext = new FoliaHostContext(plugin);
        this.extensionManager = new MCExtensionManager(-1, PLATFORM_ID);
        this.extensionManager.loadAllExtensions(this.hostContext, executor);

        PluginCommand extensionCommand = plugin.getCommand("mcaiextension");
        if (extensionCommand != null) {
            extensionCommand.setExecutor(new MCExtensionCommand(this.hostContext, this.extensionManager, executor));
            extensionCommand.setTabCompleter(new MCExtensionTabCompleter(this.extensionManager));
        } else {
            plugin.getLogger().warning("Command 'mcaiextension' is not defined in plugin.yml. Skipped command registration.");
        }
    }

    /** {@inheritDoc} */
    @Override
    public void disableExtensions(JavaPlugin plugin, Executor executor) {
        if (this.extensionManager != null && this.hostContext != null) {
            this.extensionManager.disableAllExtensions(this.hostContext, executor);
        }
    }
}
