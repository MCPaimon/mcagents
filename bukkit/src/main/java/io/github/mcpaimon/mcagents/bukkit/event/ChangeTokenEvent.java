package io.github.mcpaimon.mcagents.bukkit.event;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import org.bukkit.event.HandlerList;

/** Fired before the AI replaces an account's API key. */
public class ChangeTokenEvent extends TokenActionEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String newToken;

    /**
     * Creates the event.
     *
     * @param caller Who the AI acts for.
     * @param target The account whose key it is.
     * @param newToken The key about to be stored, in plain text.
     */
    public ChangeTokenEvent(ToolCaller caller, ToolCaller target, String newToken) {
        super(caller, target);
        this.newToken = newToken;
    }

    /** {@return the key about to be stored, in plain text} */
    public String getNewToken() {
        return this.newToken;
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
