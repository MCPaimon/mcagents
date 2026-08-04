package io.github.mcpaimon.mcagents.papermc;

import io.github.mcpaimon.mcagents.bukkit.platform.PlatformSupport;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.concurrent.Executor;

/**
 * PaperMC platform support.
 *
 * <p>Schedules off-main-thread work on the asynchronous Bukkit scheduler, which Paper inherits from Bukkit unchanged.</p>
 */
public class PaperPlatformSupport implements PlatformSupport {

    /**
     * Constructs the support object.
     *
     * <p>Instantiated by the PaperMC entry point, and by the universal engine
     * jar when it detects a PaperMC server.</p>
     */
    public PaperPlatformSupport() {
    }

    /**
     * {@inheritDoc}
     *
     * <p>Runs work on the asynchronous Bukkit scheduler.</p>
     */
    @Override
    public Executor createAsyncExecutor(JavaPlugin plugin) {
        return command -> Bukkit.getScheduler().runTaskAsynchronously(plugin, command);
    }
}
