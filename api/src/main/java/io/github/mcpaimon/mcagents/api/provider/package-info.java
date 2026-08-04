/**
 * The extension points third party plugins implement.
 *
 * <p>Holds {@link io.github.mcpaimon.mcagents.api.provider.IAIAccountProvider}, which
 * lets a plugin describe an account of its own — a clan, a team, an NPC — as a
 * type and a UUID. The AI workflow accepts any implementation wherever it
 * accepts a built-in {@code player} or {@code console} account, so a plugin can
 * take part in the workflow without this module knowing what it models.</p>
 */
package io.github.mcpaimon.mcagents.api.provider;
