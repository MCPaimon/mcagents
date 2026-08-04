package io.github.mcpaimon.mcagents.bukkit.event;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Event fired when an AI account attempts to register a new platform.
 * This event is fired asynchronously.
 */
public class CreatePlatformEvent extends Event implements Cancellable {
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
     * The account whose AI call is registering the platform.
     */
    private final AIAccount account;
    /**
     * The display name the new platform will be registered under.
     */
    private final String platformName;
    /**
     * The base URL of the new platform's API.
     */
    private final String url;

    /**
     * Constructs a new CreatePlatformEvent.
     *
     * @param account      The account attempting to create the platform.
     * @param platformName The display name of the new platform.
     * @param url          The base URL of the new platform.
     */
    public CreatePlatformEvent(AIAccount account, String platformName, String url) {
        super(true);
        this.account = account;
        this.platformName = platformName;
        this.url = url;
    }

    /**
     * Gets the account attempting to create the platform.
     *
     * @return The AIAccount instance.
     */
    public AIAccount getAccount() {
        return account;
    }

    /**
     * Gets the name of the platform being created.
     *
     * @return The platform name.
     */
    public String getPlatformName() {
        return platformName;
    }

    /**
     * Gets the URL of the platform being created.
     *
     * @return The platform URL.
     */
    public String getUrl() {
        return url;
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
