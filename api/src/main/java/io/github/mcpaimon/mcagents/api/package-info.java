/**
 * The pure Java contracts of the MCAgents framework.
 *
 * <p>This module holds interfaces and immutable models only — no
 * implementation, no platform type, and no database driver type. It is the
 * layer every other module compiles against:
 * {@link io.github.mcpaimon.mcagents.api.database} carries the persistence contract,
 * {@link io.github.mcpaimon.mcagents.api.model} the domain records, and
 * {@link io.github.mcpaimon.mcagents.api.provider} the extension point third party
 * plugins implement.</p>
 *
 * <p>Everything asynchronous is expressed with
 * {@link java.util.concurrent.CompletableFuture}, so no contract here forces a
 * caller onto a particular thread.</p>
 */
package io.github.mcpaimon.mcagents.api;
