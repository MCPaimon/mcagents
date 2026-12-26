package io.github.mcpaimon.mcagents.tools.agent;

import io.github.mcengine.mclibs.api.agent.Modality;

/**
 * Starts the slaves a master asks for through {@code spawn_slave}.
 *
 * <p>Each master spawns into its own session, so nothing is shared between sessions.</p>
 */
@FunctionalInterface
public interface SlaveSpawner {

    /**
     * Starts a slave. Its report reaches the master later.
     *
     * @param agentId  The id the master gave the slave; unique within its session.
     * @param type     The kind of agent.
     * @param modality The modality the slave runs on; always available.
     * @param scope    What the slave may work on, and nothing else.
     * @param task     The work the slave is given.
     * @return Why it was not started, blank when it was.
     */
    String spawn(String agentId, AGENT_TYPE type, Modality modality, String scope, String task);
}
