package io.github.mcpaimon.mcagents.foliamc;

import io.github.mcpaimon.mcagents.bukkit.AbstractMCAgentsPlugin;
import io.github.mcpaimon.mcagents.bukkit.platform.PlatformSupport;

/**
 * FoliaMC entry point.
 *
 * <p>Installs FoliaMC support and inherits the whole enable and disable
 * lifecycle from {@link AbstractMCAgentsPlugin}.</p>
 */
public class MCAgentsPlugin extends AbstractMCAgentsPlugin {

    /** {@inheritDoc} */
    @Override
    protected PlatformSupport createPlatformSupport() {
        return new FoliaPlatformSupport();
    }
}
