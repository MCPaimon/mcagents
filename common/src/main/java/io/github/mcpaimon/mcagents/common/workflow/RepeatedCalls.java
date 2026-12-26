package io.github.mcpaimon.mcagents.common.workflow;

import io.github.mcpaimon.mcagents.common.client.ToolCall;

import java.util.List;

/** Notices an agent that makes the same calls again and again, which without a limit would never end. */
final class RepeatedCalls {

    private static final int TOO_OFTEN = 3;

    private List<ToolCall> last = List.of();
    private int times;

    /** Counts a round of calls, and tells whether it is the third in a row that asks for exactly the same. */
    boolean isTooOften(List<ToolCall> calls) {
        this.times = calls.equals(this.last) ? this.times + 1 : 1;
        this.last = calls;
        return !calls.isEmpty() && this.times >= TOO_OFTEN;
    }
}
