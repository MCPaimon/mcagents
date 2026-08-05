/**
 * One handler per {@code /agents} subcommand.
 *
 * <p>There are two, and there is meant to be no third: {@code token} stores the
 * caller's own OpenRouter API key and {@code model} selects the model it talks
 * to. MCAgents is the provider the ecosystem is built on, not a place to talk to
 * an AI from — a command that sends a prompt belongs in the plugin that owns
 * that conversation, such as MCAgentsChat.</p>
 */
package io.github.mcpaimon.mcagents.bukkit.command.utils;
