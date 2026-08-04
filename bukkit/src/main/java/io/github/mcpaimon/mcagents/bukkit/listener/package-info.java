/**
 * The chat listeners that feed AI sessions.
 *
 * <p>Holds {@link io.github.mcpaimon.mcagents.bukkit.listener.MCAgentsListener}, which
 * captures the messages of accounts in an AI session — player chat at highest
 * priority, and console lines while a console session is active — and answers
 * them through the provider, in ask mode or in continued chat mode.</p>
 */
package io.github.mcpaimon.mcagents.bukkit.listener;
