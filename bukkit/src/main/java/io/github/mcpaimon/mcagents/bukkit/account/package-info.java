/**
 * Who a prompt runs as, and where its credential comes from.
 *
 * <p>{@link io.github.mcpaimon.mcagents.bukkit.account.ConfiguredAccount} holds
 * the two identities whose model and token live in {@code config.yml} — the
 * console and the automated tester — and
 * {@link io.github.mcpaimon.mcagents.bukkit.account.PromptCredentials} picks
 * between that source and the account's own stored token, so every command and
 * listener resolves a credential the same way.</p>
 */
package io.github.mcpaimon.mcagents.bukkit.account;
