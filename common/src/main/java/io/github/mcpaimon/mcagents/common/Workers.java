package io.github.mcpaimon.mcagents.common;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * The threads MCAgents waits on. The common pool of the JVM is shared with
 * every plugin and has one thread on a small host, so nothing may wait there.
 */
public final class Workers {

    /** Runs each task on a virtual thread of its own. */
    public static final Executor POOL = Executors.newVirtualThreadPerTaskExecutor();

    private Workers() {
    }
}
