package io.github.mcpaimon.mcagents.foliamc;

import io.github.mcpaimon.mcagents.bukkit.platform.PlatformSupport;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.concurrent.Executor;

/**
 * FoliaMC platform support.
 *
 * <p>Schedules off-main-thread work on Folia's global async scheduler. Folia has no single main thread, so the Bukkit scheduler this replaces does not exist there at all.</p>
 */
public class FoliaPlatformSupport implements PlatformSupport {

    /**
     * Constructs the support object.
     *
     * <p>Instantiated by the FoliaMC entry point, and by the universal engine
     * jar when it detects a FoliaMC server.</p>
     */
    public FoliaPlatformSupport() {
    }

    /**
     * {@inheritDoc}
     *
     * <p>Runs work on Folia's global async scheduler, which is region independent and therefore safe to call from anywhere.</p>
     */
    @Override
    public Executor createAsyncExecutor(JavaPlugin plugin) {
        return command -> Bukkit.getAsyncScheduler().runNow(plugin, task -> command.run());
    }
}
