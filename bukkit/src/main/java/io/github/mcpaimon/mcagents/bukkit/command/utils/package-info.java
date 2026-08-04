/**
 * One handler per {@code /ai} subcommand.
 *
 * <p>Each {@code Handle*} class owns a single subcommand — ask, chat, prompt,
 * tester, active set, token set, reload, and help — so a subcommand can be read
 * and changed on its own. The handlers take the command as their context and
 * reach the AI only through {@code MCAgentsProvider}.</p>
 */
package io.github.mcpaimon.mcagents.bukkit.command.utils;
