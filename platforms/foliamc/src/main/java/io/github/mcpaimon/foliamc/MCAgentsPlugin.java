package io.github.mcpaimon.foliamc;

import io.github.mcpaimon.bukkit.AbstractMCAgentsPlugin;
import io.github.mcpaimon.bukkit.platform.PlatformSupport;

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
