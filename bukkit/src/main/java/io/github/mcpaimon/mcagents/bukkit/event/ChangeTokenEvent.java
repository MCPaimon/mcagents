package io.github.mcpaimon.mcagents.bukkit.event;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import org.bukkit.event.HandlerList;

/** Fired before a person is asked for the API key the AI wants to replace. It never holds the key. */
public class ChangeTokenEvent extends TokenActionEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    /**
     * Creates the event.
     *
     * @param caller Who the AI acts for.
     * @param target The account whose key it is.
     */
    public ChangeTokenEvent(ToolCaller caller, ToolCaller target) {
        super(caller, target);
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    /** {@return the listeners, which Bukkit looks up by this name} */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
