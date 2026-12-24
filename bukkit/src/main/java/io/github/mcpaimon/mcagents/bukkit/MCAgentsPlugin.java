package io.github.mcpaimon.mcagents.bukkit;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * The class the server loads. It only hands the server's calls to {@link MCAgentsLifecycle};
 * the API of the plugin is {@code MCAgentsProvider}.
 */
public final class MCAgentsPlugin extends JavaPlugin {

    private MCAgentsLifecycle lifecycle;

    @Override
    public void onEnable() {
        lifecycle = new MCAgentsLifecycle(this);
        lifecycle.start();
    }

    @Override
    public void onDisable() {
        lifecycle.stop();
    }
}
