package io.github.mcpaimon.mcagents.papermc;

import io.github.mcpaimon.mcagents.bukkit.AbstractMCAgentsPlugin;
import io.github.mcpaimon.mcagents.bukkit.platform.PlatformSupport;

/**
 * PaperMC entry point.
 *
 * <p>Installs PaperMC support and inherits the whole enable and disable
 * lifecycle from {@link AbstractMCAgentsPlugin}.</p>
 */
public class MCAgentsPlugin extends AbstractMCAgentsPlugin {

    /** {@inheritDoc} */
    @Override
    protected PlatformSupport createPlatformSupport() {
        return new PaperPlatformSupport();
    }
}
