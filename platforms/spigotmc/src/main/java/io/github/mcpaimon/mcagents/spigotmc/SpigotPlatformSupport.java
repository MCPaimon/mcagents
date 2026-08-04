package io.github.mcpaimon.mcagents.spigotmc;

import io.github.mcpaimon.mcagents.bukkit.platform.PlatformSupport;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.concurrent.Executor;

/**
 * SpigotMC platform support.
 *
 * <p>Schedules off-main-thread work on the asynchronous Bukkit scheduler.</p>
 */
public class SpigotPlatformSupport implements PlatformSupport {

    /**
     * Constructs the support object.
     *
     * <p>Instantiated by the SpigotMC entry point, and by the universal engine
     * jar when it detects a SpigotMC server.</p>
     */
    public SpigotPlatformSupport() {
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
