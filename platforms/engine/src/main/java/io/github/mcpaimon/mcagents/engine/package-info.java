/**
 * The universal MCAgents entry point.
 *
 * <p>Holds {@link io.github.mcpaimon.mcagents.engine.MCAgentsEnginePlugin}, which
 * detects the running server at enable time and installs the matching
 * {@link io.github.mcpaimon.mcagents.bukkit.platform.PlatformSupport}. One shaded jar
 * therefore runs on SpigotMC, PaperMC, and Folia, and an operator no longer has
 * to match a download to their server.</p>
 *
 * <p>The module bundles the three platform modules and contains no platform
 * logic of its own.</p>
 */
package io.github.mcpaimon.mcagents.engine;
