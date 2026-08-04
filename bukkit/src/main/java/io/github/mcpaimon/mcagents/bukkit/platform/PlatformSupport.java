package io.github.mcpaimon.mcagents.bukkit.platform;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.concurrent.Executor;

/**
 * The behaviour that genuinely differs between server platforms, behind one
 * interface.
 *
 * <p>What differs is how work is scheduled off the main thread: SpigotMC and
 * PaperMC have one scheduler, while Folia has no single main thread and
 * schedules per region instead. That is platform API, so it is implemented in a
 * platform module and never named here.</p>
 *
 * <p>Gathering it behind one object is what lets a single jar serve every
 * platform. A per-platform plugin returns its own implementation from
 * {@code AbstractMCAgentsPlugin.createPlatformSupport()}, and the universal
 * engine jar detects the running server and returns the matching one — the
 * bootstrap above it cannot tell the difference.</p>
 *
 * <p>Implement this when adding a platform. Do not grow a second bootstrap
 * beside {@code AbstractMCAgentsPlugin}.</p>
 */
public interface PlatformSupport {

    /**
     * Creates the executor that runs work off the main thread on this platform.
     *
     * <p>On SpigotMC and PaperMC this is the asynchronous Bukkit scheduler; on
     * Folia, where {@code Bukkit.getScheduler()} does not exist, it is the
     * global async scheduler.</p>
     *
     * <p>The plugin's own persistence and AI calls do not go through it — those
     * run on {@link java.util.concurrent.CompletableFuture} and its threads. It
     * is here for work that has to be handed back to the server correctly on
     * every platform, and reaches callers through
     * {@code AbstractMCAgentsPlugin.getAsyncExecutor()}.</p>
     *
     * @param plugin The plugin the work is scheduled for.
     * @return The platform's asynchronous executor.
     */
    Executor createAsyncExecutor(JavaPlugin plugin);
}
