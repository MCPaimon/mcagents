package io.github.mcpaimon.mcagents.tools.agent;

import io.github.mcengine.mclibs.api.agent.Modality;

import java.util.concurrent.CompletableFuture;

/**
 * Runs one agent that a manager asked for through {@code spawn_agent}.
 *
 * <p>The workflow that owns the manager supplies this, so each manager spawns
 * into its own session and nothing is shared between sessions.</p>
 */
@FunctionalInterface
public interface AgentSpawner {

    /**
     * Runs an agent on one task and reports what it answered.
     *
     * @param agentId  The id the manager gave the agent; unique within its session.
     * @param type     The kind of agent.
     * @param modality The modality the agent runs on; always available.
     * @param task     The work the agent is given.
     * @return A future completing with the agent's answer, or with a message
     *         saying why it has none.
     */
    CompletableFuture<String> spawn(String agentId, AGENT_TYPE type, Modality modality, String task);
}
