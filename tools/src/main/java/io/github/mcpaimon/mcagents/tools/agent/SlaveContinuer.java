package io.github.mcpaimon.mcagents.tools.agent;

/** Gives a slave of a session more to do, for a master that asks through {@code continue_slave}. */
@FunctionalInterface
public interface SlaveContinuer {

    /**
     * Gives a slave more to do, whether it still works or is done.
     *
     * @param agentId The id of the slave.
     * @param scope   The whole scope it has from now on.
     * @param task    What it does as well.
     * @return Why it cannot, blank when it goes on.
     */
    String goOn(String agentId, String scope, String task);
}
