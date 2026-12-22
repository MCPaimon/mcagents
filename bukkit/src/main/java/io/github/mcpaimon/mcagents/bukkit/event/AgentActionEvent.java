package io.github.mcpaimon.mcagents.bukkit.event;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;

/**
 * Something the AI is about to do for a caller. It is fired on the thread the
 * tool runs on, never on the main thread.
 */
public abstract class AgentActionEvent extends Event implements Cancellable {

    private final ToolCaller caller;
    private boolean cancelled;
    private String cancelReason = "Action blocked by server policy or another plugin.";

    /**
     * Creates the event.
     *
     * @param caller Who the AI acts for.
     */
    protected AgentActionEvent(ToolCaller caller) {
        super(true);
        this.caller = caller;
    }

    /** {@return who the AI acts for} */
    public ToolCaller getCaller() {
        return this.caller;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    /** {@return the reason the AI is told when the event is cancelled} */
    public String getCancelReason() {
        return this.cancelReason;
    }

    /**
     * Sets the reason the AI is told when the event is cancelled.
     *
     * @param cancelReason The reason.
     */
    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }
}
