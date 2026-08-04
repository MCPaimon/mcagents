/**
 * The Bukkit events MCAgents fires for other plugins.
 *
 * <p>Each administrative action the AI can take — registering a platform or a
 * model, and setting, changing, reading, or deleting a token — is announced
 * here before it happens, so another plugin can observe it or veto it. The
 * workflow also fires
 * {@link io.github.mcpaimon.mcagents.bukkit.event.PreGenerateSummaryEvent} with the
 * accumulated tool results, which lets a plugin add context before the AI
 * writes its final answer.</p>
 */
package io.github.mcpaimon.mcagents.bukkit.event;
