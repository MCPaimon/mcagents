package io.github.mcpaimon.mcagents.bukkit.event;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Event fired when an AI account attempts to register a new model.
 * This event is fired asynchronously.
 */
public class CreateModelEvent extends Event implements Cancellable {
    /**
     * The handler list every listener of this event is registered on.
     */
    private static final HandlerList HANDLERS = new HandlerList();
    /**
     * Whether a listener has vetoed the action. The tool reports the veto to
     * the AI instead of carrying it out.
     */
    private boolean cancelled = false;
    /**
     * The message the AI is told when the action is vetoed. Carries a default
     * so a listener may cancel without explaining itself.
     */
    private String cancelReason = "Action blocked by server policy or another plugin.";
    /**
     * The account whose AI call is registering the model.
     */
    private final AIAccount account;
    /**
     * The platform the model is being registered under.
     */
    private final String platformName;
    /**
     * The model identifier being registered, as the platform's API names it.
     */
    private final String modelId;

    /**
     * Constructs a new CreateModelEvent.
     *
     * @param account      The account attempting to create the model.
     * @param platformName The name of the platform the model belongs to.
     * @param modelId      The ID of the new model.
     */
    public CreateModelEvent(AIAccount account, String platformName, String modelId) {
        super(true);
        this.account = account;
        this.platformName = platformName;
        this.modelId = modelId;
    }

    /**
     * Gets the account attempting to create the model.
     *
     * @return The AIAccount instance.
     */
    public AIAccount getAccount() {
        return account;
    }

    /**
     * Gets the name of the platform.
     *
     * @return The platform name.
     */
    public String getPlatformName() {
        return platformName;
    }

    /**
     * Gets the ID of the model being created.
     *
     * @return The model ID.
     */
    public String getModelId() {
        return modelId;
    }

    /** {@inheritDoc} */
    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    /** {@inheritDoc} */
    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    /**
     * Gets the reason why this event was cancelled.
     *
     * @return The cancellation reason.
     */
    public String getCancelReason() {
        return cancelReason;
    }

    /**
     * Sets the reason why this event is cancelled.
     *
     * @param cancelReason The cancellation reason.
     */
    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }

    /** {@inheritDoc} */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    /**
     * Gets the handler list, as Bukkit's event registration requires of every
     * event class.
     *
     * @return The shared handler list of this event type.
     */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
