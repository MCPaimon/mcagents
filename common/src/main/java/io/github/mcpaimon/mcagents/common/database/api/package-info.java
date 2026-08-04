/**
 * The the MCAgents central API server storage backend.
 *
 * <p>Implements {@link io.github.mcpaimon.mcagents.api.database.IAIDatabase} for
 * the MCAgents central API server and nothing more: it stores and reads the six entities, leaving
 * encryption, caching, and the AI workflow to
 * {@link io.github.mcpaimon.mcagents.common.MCAgentsProvider}.</p>
 *
 * <p><strong>Internal.</strong> The backend is built by the package-private
 * {@code DatabaseFactory} and never handed out, so no module outside
 * {@code common} names this package; the boundary is enforced by
 * {@code ArchitectureBoundaryTest}.</p>
 */
package io.github.mcpaimon.mcagents.common.database.api;
