/**
 * The {@code /ai} command.
 *
 * <p>Holds {@link io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand}, the
 * executor every subcommand is dispatched from, together with the platform and
 * model caches the tab completer reads. The subcommand bodies live in
 * {@link io.github.mcpaimon.mcagents.bukkit.command.utils} so this class stays a router
 * rather than a place logic accumulates.</p>
 */
package io.github.mcpaimon.mcagents.bukkit.command;
