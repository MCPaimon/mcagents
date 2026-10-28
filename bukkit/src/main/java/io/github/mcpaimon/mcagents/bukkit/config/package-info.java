/**
 * Typed views of {@code config.yml}.
 *
 * <p>Holds {@link io.github.mcpaimon.mcagents.bukkit.config.AgentsConfig}, the
 * {@code agents} block: the server default model and the server's OpenRouter
 * API key, which plugins built on MCAgents read when their own {@code agents}
 * values are {@code global}; and
 * {@link io.github.mcpaimon.mcagents.bukkit.config.WorkflowConfig}, the
 * iteration limit of the manager and its agents; and
 * {@link io.github.mcpaimon.mcagents.bukkit.config.DatabaseOptions}, the
 * connection settings of the configured storage backend.</p>
 */
package io.github.mcpaimon.mcagents.bukkit.config;
