/**
 * The immutable domain models of the AI API.
 *
 * <p>Every type here is a {@code record} mirroring one storage table:
 * {@link io.github.mcpaimon.mcagents.api.model.AIPlatform} and
 * {@link io.github.mcpaimon.mcagents.api.model.AIModel} describe the configured AI
 * endpoints, {@link io.github.mcpaimon.mcagents.api.model.AIAccount} and
 * {@link io.github.mcpaimon.mcagents.api.model.AIActiveSession} describe who is talking
 * and through which model, {@link io.github.mcpaimon.mcagents.api.model.AIPrompt} holds
 * a reusable prompt, and {@link io.github.mcpaimon.mcagents.api.model.AILog} records a
 * completed conversation.</p>
 *
 * <p>The records carry data only: they never validate, format, or reach
 * storage, so both the pure Java layer and the platform layer can pass them
 * around freely.</p>
 */
package io.github.mcpaimon.mcagents.api.model;
