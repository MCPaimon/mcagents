package io.github.mcpaimon.mcagents.bukkit.event;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import org.bukkit.event.HandlerList;

/** Fired before the AI stores an account's API key. */
public class SetTokenEvent extends TokenActionEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String token;

    /**
     * Creates the event.
     *
     * @param caller Who the AI acts for.
     * @param target The account whose key it is.
     * @param token The key about to be stored, in plain text.
     */
    public SetTokenEvent(ToolCaller caller, ToolCaller target, String token) {
        super(caller, target);
        this.token = token;
    }

    /** {@return the key about to be stored, in plain text} */
    public String getToken() {
        return this.token;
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
