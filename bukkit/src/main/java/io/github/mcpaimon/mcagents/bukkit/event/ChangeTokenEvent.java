package io.github.mcpaimon.mcagents.bukkit.event;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Event fired when an AI account attempts to change an API token.
 * This event is fired asynchronously.
 */
public class ChangeTokenEvent extends Event implements Cancellable {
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
     * The account whose AI call triggered this action.
     */
    private final AIAccount executorAccount;
    /**
     * The type of the account being acted on, which is not always the
     * executor's own.
     */
    private final String targetAccountType;
    /**
     * The identifier of the account being acted on.
     */
    private final String targetAccountUuid;
    /**
     * The platform whose token is being replaced, or null to apply the change
     * to the account's active session.
     */
    private final String platformName;
    /**
     * The replacement token, in plain text: it is encrypted only once it passes
     * the provider.
     */
    private final String newToken;

    /**
     * Constructs a new ChangeTokenEvent.
     *
     * @param executorAccount   The account executing the tool.
     * @param targetAccountType The account type being modified.
     * @param targetAccountUuid The UUID of the account being modified.
     * @param platformName      The name of the platform, or null if changing the active session's token.
     * @param newToken          The new token being set.
     */
    public ChangeTokenEvent(AIAccount executorAccount, String targetAccountType, String targetAccountUuid, String platformName, String newToken) {
        super(true);
        this.executorAccount = executorAccount;
        this.targetAccountType = targetAccountType;
        this.targetAccountUuid = targetAccountUuid;
        this.platformName = platformName;
        this.newToken = newToken;
    }

    /**
     * Gets the account attempting to change the token.
     *
     * @return The AIAccount instance of the executor.
     */
    public AIAccount getExecutorAccount() {
        return executorAccount;
    }

    /**
     * Gets the target account type being modified (e.g., player, clan).
     *
     * @return The target account type.
     */
    public String getTargetAccountType() {
        return targetAccountType;
    }

    /**
     * Gets the target account UUID being modified.
     *
     * @return The target account UUID.
     */
    public String getTargetAccountUuid() {
        return targetAccountUuid;
    }

    /**
     * Gets the name of the platform for which the token is being changed.
     *
     * @return The platform name, or null if applying to the active session.
     */
    public String getPlatformName() {
        return platformName;
    }

    /**
     * Gets the new token that will be set.
     *
     * @return The new API token.
     */
    public String getNewToken() {
        return newToken;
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
