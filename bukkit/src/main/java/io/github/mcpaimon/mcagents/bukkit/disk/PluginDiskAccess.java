package io.github.mcpaimon.mcagents.bukkit.disk;

import io.github.mcengine.mclibs.api.disk.DiskAccess;
import io.github.mcengine.mclibs.api.disk.DiskFolder;
import io.github.mcengine.mclibs.common.disk.PluginFolder;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.StackWalker.Option;

/**
 * Opens {@code plugins/{name}/} for the plugin that asks. Which plugin that is comes from the class
 * that calls, not from what it says, so no plugin reaches the folder of another one.
 */
public final class PluginDiskAccess implements DiskAccess {

    private static final StackWalker CALLERS = StackWalker.getInstance(Option.RETAIN_CLASS_REFERENCE);

    @Override
    public DiskFolder open() {
        Class<?> caller = CALLERS.getCallerClass();
        try {
            return new PluginFolder(JavaPlugin.getProvidingPlugin(caller).getDataFolder().toPath());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Only a plugin can open its folder, and " + caller.getName() + " is in none.", e);
        }
    }
}
