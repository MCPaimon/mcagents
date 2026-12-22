package io.github.mcpaimon.mcagents.bukkit.event;

import io.github.mcengine.mclibs.api.agent.ToolCaller;

/** Something the AI is about to do with an account's API key. */
public abstract class TokenActionEvent extends AgentActionEvent {

    private final ToolCaller target;

    /**
     * Creates the event.
     *
     * @param caller Who the AI acts for.
     * @param target The account whose key it is.
     */
    protected TokenActionEvent(ToolCaller caller, ToolCaller target) {
        super(caller);
        this.target = target;
    }

    /** {@return the account whose key it is} */
    public ToolCaller getTarget() {
        return this.target;
    }
}
