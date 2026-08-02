package io.github.mcpaimon.bukkit.platform;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.concurrent.Executor;

/**
 * Everything that genuinely differs between the server platforms, behind one
 * interface.
 *
 * <p>Two things vary: how work is scheduled off the main thread, and which host
 * context the extension manager runs on. Both are platform API, so both are
 * implemented in a platform module and neither appears in this one.</p>
 *
 * <p>Gathering them here is what lets a single jar serve every platform. A
 * per-platform plugin returns its own implementation from
 * {@code AbstractMCAgentsPlugin.createPlatformSupport()}, and the universal
 * engine jar detects the running server and returns the matching one — the
 * bootstrap above it cannot tell the difference.</p>
 */
public interface PlatformSupport {

    /**
     * Creates the executor that runs work off the main thread on this platform.
     *
     * <p>On SpigotMC and PaperMC this is the asynchronous Bukkit scheduler; on
     * Folia, which has no single main thread and therefore no
     * {@code Bukkit.getScheduler()}, it is the global async scheduler.</p>
     *
     * @param plugin The plugin the work is scheduled for.
     * @return The platform's asynchronous executor.
     */
    Executor createAsyncExecutor(JavaPlugin plugin);

    /**
     * Loads the extensions for this platform and registers their command.
     *
     * <p>Called at the end of a successful enable, once the provider and the
     * core features are ready, so an extension can rely on both.</p>
     *
     * @param plugin   The plugin extensions are loaded into.
     * @param executor The asynchronous executor extensions are loaded on.
     */
    void enableExtensions(JavaPlugin plugin, Executor executor);

    /**
     * Unloads the extensions for this platform.
     *
     * @param plugin   The plugin extensions are unloaded from.
     * @param executor The executor to unload on. It runs work asynchronously
     *                 while the plugin is still enabled and inline once the
     *                 server has begun shutting it down, because a disabled
     *                 plugin can no longer schedule tasks.
     */
    void disableExtensions(JavaPlugin plugin, Executor executor);
}
