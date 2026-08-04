/**
 * The persistence contract of the AI API.
 *
 * <p>Holds {@link io.github.mcpaimon.mcagents.api.database.IAIDatabase}, the single
 * interface every storage backend implements. The contract is pure Java and
 * fully asynchronous: no platform type and no database driver type appears in
 * it, and every operation returns a
 * {@link java.util.concurrent.CompletableFuture}.</p>
 *
 * <p>Implementations live in the {@code common} module and are never reached
 * directly. Consumers obtain storage through
 * {@code MCAgentsProvider.create(String, java.util.Map)} and then talk to the
 * provider.</p>
 */
package io.github.mcpaimon.mcagents.api.database;
