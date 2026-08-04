/**
 * The cross platform core of MCAgents.
 *
 * <p>This module is pure Java: it holds the data layer, the AI workflow, and
 * the token encryption, and never touches a platform type. Its whole public
 * surface is {@link io.github.mcpaimon.mcagents.common.MCAgentsProvider} — the single
 * source of truth every consumer goes through.</p>
 *
 * <p>The provider owns the storage backend and the workflow client and keeps
 * both private, so the {@link io.github.mcpaimon.mcagents.common.database} backends and
 * the {@link io.github.mcpaimon.mcagents.common.client} client are unreachable from
 * outside this module. Callers build a provider with
 * {@code MCAgentsProvider.create} and talk to it alone; the package-private
 * {@code DatabaseFactory} is the one place a concrete backend is named.</p>
 */
package io.github.mcpaimon.mcagents.common;
