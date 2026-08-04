package io.github.mcpaimon.mcagents.engine;

import io.github.mcpaimon.mcagents.bukkit.AbstractMCAgentsPlugin;
import io.github.mcpaimon.mcagents.bukkit.platform.PlatformSupport;
import io.github.mcpaimon.mcagents.foliamc.FoliaPlatformSupport;
import io.github.mcpaimon.mcagents.papermc.PaperPlatformSupport;
import io.github.mcpaimon.mcagents.spigotmc.SpigotPlatformSupport;

/**
 * Universal entry point.
 *
 * <p>A single jar supports SpigotMC, PaperMC, and Folia. The running server is
 * detected at enable time and the matching {@link PlatformSupport} is
 * installed, so one artifact behaves correctly everywhere and an operator no
 * longer has to match a download to their server. Everything else is inherited
 * from {@link AbstractMCAgentsPlugin}.</p>
 *
 * <p>This module carries no platform logic of its own. It bundles the three
 * platform modules and picks between them, which is why adding it costs one
 * class rather than a fourth copy of the bootstrap.</p>
 */
public class MCAgentsEnginePlugin extends AbstractMCAgentsPlugin {

    /**
     * The server platforms the universal jar can run on.
     */
    public enum ServerPlatform {
        /**
         * Folia and its regionised, multi-threaded schedulers.
         */
        FOLIA,
        /**
         * PaperMC and its downstream forks.
         */
        PAPER,
        /**
         * SpigotMC and its downstream forks; the fallback.
         */
        SPIGOT
    }

    /**
     * {@inheritDoc}
     *
     * <p>Detects the running server and installs the support matching it.</p>
     */
    @Override
    protected PlatformSupport createPlatformSupport() {
        ServerPlatform platform = detectPlatform();
        return switch (platform) {
            case FOLIA -> {
                getLogger().info("Detected Folia server. Installing the region-aware Folia support.");
                yield new FoliaPlatformSupport();
            }
            case PAPER -> {
                getLogger().info("Detected Paper server. Installing the Paper support.");
                yield new PaperPlatformSupport();
            }
            case SPIGOT -> {
                getLogger().info("Detected Spigot server. Installing the Spigot support.");
                yield new SpigotPlatformSupport();
            }
        };
    }

    /**
     * Detects which server platform this jar is running on.
     *
     * <p>Folia is probed first, because its regionised server class exists only
     * there and Folia also answers to the Paper probe. Paper is probed next,
     * since its config class is absent on plain Spigot. Spigot is the fallback
     * when neither is present, which is also the right answer for any fork that
     * exposes neither marker.</p>
     *
     * @return The detected platform.
     */
    private ServerPlatform detectPlatform() {
        if (classExists("io.papermc.paper.threadedregions.RegionizedServer")) {
            return ServerPlatform.FOLIA;
        }
        if (classExists("com.destroystokyo.paper.PaperConfig")) {
            return ServerPlatform.PAPER;
        }
        return ServerPlatform.SPIGOT;
    }

    /**
     * Checks whether a class is present on the runtime classpath.
     *
     * <p>Reflection is what keeps this module free of a compile-time dependency
     * on the Paper and Folia APIs, which cannot both be declared alongside the
     * Spigot one.</p>
     *
     * @param className The fully qualified class name to probe.
     * @return True when the class can be loaded, false otherwise.
     */
    private boolean classExists(String className) {
        try {
            Class.forName(className);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
