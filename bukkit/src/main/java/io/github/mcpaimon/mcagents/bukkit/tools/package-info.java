/**
 * The AI tools that ship with the plugin.
 *
 * <p>Two kinds live here. The built-in tools implement
 * {@link io.github.mcpaimon.mcagents.tools.AITool} directly and cover account tokens
 * ({@code set_token}, {@code change_token}, {@code get_token},
 * {@code delete_token}), system configuration ({@code create_model}), and the
 * prompt registry ({@code create_prompt},
 * {@code add_prompt_tools}). Alongside them,
 * {@link io.github.mcpaimon.mcagents.bukkit.tools.CustomToolLoader} and
 * {@link io.github.mcpaimon.mcagents.bukkit.tools.ScriptAITool} turn external scripts
 * into tools at runtime.</p>
 *
 * <p>{@link io.github.mcpaimon.mcagents.bukkit.tools.ToolPermissions} holds the shared
 * permission checks, so every operator-only tool verifies access the same
 * way. {@link io.github.mcpaimon.mcagents.bukkit.tools.BukkitToolAccess} decides
 * which tools a caller is offered and may run (OP or the tool's node), and
 * {@link io.github.mcpaimon.mcagents.bukkit.tools.ToolPermissionRegistrar}
 * declares the nodes no plugin declared itself.</p>
 */
package io.github.mcpaimon.mcagents.bukkit.tools;
