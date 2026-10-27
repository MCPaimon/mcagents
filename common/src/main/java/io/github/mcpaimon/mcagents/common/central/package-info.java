/**
 * The client side of the central server ({@code MCEngine/server-expressjs}).
 *
 * <p>Used when {@code database.type} is {@code central}: {@link io.github.mcpaimon.mcagents.common.central.MCAgentsAPI}
 * implements {@link io.github.mcpaimon.mcagents.api.database.IAIDatabase} against the server's
 * {@code /api/mcagents} routes and nothing more: it stores and reads the six entities, leaving
 * encryption, caching, and the AI workflow to
 * {@link io.github.mcpaimon.mcagents.common.MCAgentsProvider}. Every request carries the
 * {@code central_server.token} as a Bearer token and gives up after
 * {@code central_server.timeout_seconds}.</p>
 *
 * <p><strong>Internal.</strong> The client is built by the package-private
 * {@code DatabaseFactory} and never handed out, so no module outside
 * {@code common} names this package; the boundary is enforced by
 * {@code ArchitectureBoundaryTest}.</p>
 */
package io.github.mcpaimon.mcagents.common.central;
