/**
 * Who a request runs as.
 *
 * <p>{@link io.github.mcpaimon.mcagents.bukkit.account.CallerIdentity} is the
 * single place that answers it: a player runs as themselves and spends the key
 * they stored, and everything else — the console, an administrative action,
 * anything acting for the server — runs as the server and spends
 * {@code server_openrouter_api_key}. Which key that means is then decided by
 * the provider from the caller type alone.</p>
 */
package io.github.mcpaimon.mcagents.bukkit.account;
