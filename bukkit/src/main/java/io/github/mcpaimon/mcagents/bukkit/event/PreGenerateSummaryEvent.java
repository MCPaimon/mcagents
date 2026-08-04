package io.github.mcpaimon.mcagents.bukkit.event;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Event fired before the AI generates its final summary in the second round.
 * This allows other plugins to append custom context or messages to the tool results.
 * This event is fired asynchronously.
 */
public class PreGenerateSummaryEvent extends Event {
    /**
     * The handler list every listener of this event is registered on.
     */
    private static final HandlerList HANDLERS = new HandlerList();
    /**
     * The account the prompt is being answered for.
     */
    private final AIAccount account;
    /**
     * The original prompt, offered as read-only context for a listener
     * deciding what to add.
     */
    private final String prompt;
    /**
     * The accumulated tool results the AI will summarize. A listener may
     * rewrite this to add context before the final answer is written.
     */
    private String toolResults;

    /**
     * Constructs a new PreGenerateSummaryEvent.
     *
     * @param account     The AI account processing the prompt.
     * @param prompt      The original user prompt.
     * @param toolResults The raw string results from the executed tools.
     */
    public PreGenerateSummaryEvent(AIAccount account, String prompt, String toolResults) {
        super(true); // Is async
        this.account = account;
        this.prompt = prompt;
        this.toolResults = toolResults;
    }

    /**
     * Gets the account processing the prompt.
     *
     * @return The AIAccount instance.
     */
    public AIAccount getAccount() {
        return account;
    }

    /**
     * Gets the original prompt sent by the user.
     *
     * @return The user prompt.
     */
    public String getPrompt() {
        return prompt;
    }

    /**
     * Gets the current tool results that will be sent to the AI.
     *
     * @return The tool results string.
     */
    public String getToolResults() {
        return toolResults;
    }

    /**
     * Overrides the tool results entirely.
     *
     * @param toolResults The new tool results string.
     */
    public void setToolResults(String toolResults) {
        this.toolResults = toolResults;
    }

    /**
     * Appends additional context or messages to the current tool results.
     *
     * @param additionalContext The context to append.
     */
    public void appendToolResult(String additionalContext) {
        if (this.toolResults == null || this.toolResults.isEmpty()) {
            this.toolResults = additionalContext;
        } else {
            this.toolResults += "\n" + additionalContext;
        }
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
