/**
 * The seam between the shared bootstrap and the platform APIs.
 *
 * <p>Holds {@link io.github.mcpaimon.mcagents.bukkit.platform.PlatformSupport}, which
 * gathers the two things that genuinely differ per server platform — the
 * asynchronous executor and the extension host context — so the bootstrap can
 * take one object instead of naming a platform type.</p>
 *
 * <p>Implementations live in the platform modules, never here: this module
 * stays on the pure Bukkit API.</p>
 */
package io.github.mcpaimon.mcagents.bukkit.platform;
