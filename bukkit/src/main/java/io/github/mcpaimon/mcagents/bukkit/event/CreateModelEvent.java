package io.github.mcpaimon.mcagents.bukkit.event;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import org.bukkit.event.HandlerList;

/** Fired before the AI registers a model for the whole server. */
public class CreateModelEvent extends AgentActionEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String modelId;

    /**
     * Creates the event.
     *
     * @param caller Who the AI acts for.
     * @param modelId The model about to be registered.
     */
    public CreateModelEvent(ToolCaller caller, String modelId) {
        super(caller);
        this.modelId = modelId;
    }

    /** {@return the model about to be registered} */
    public String getModelId() {
        return this.modelId;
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
