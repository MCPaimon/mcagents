package io.github.mcpaimon.mcagents.spigotmc;

import io.github.mcpaimon.mcagents.bukkit.AbstractMCAgentsPlugin;
import io.github.mcpaimon.mcagents.bukkit.platform.PlatformSupport;

/**
 * SpigotMC entry point.
 *
 * <p>Installs SpigotMC support and inherits the whole enable and disable
 * lifecycle from {@link AbstractMCAgentsPlugin}.</p>
 */
public class MCAgentsPlugin extends AbstractMCAgentsPlugin {

    /** {@inheritDoc} */
    @Override
    protected PlatformSupport createPlatformSupport() {
        return new SpigotPlatformSupport();
    }
}
