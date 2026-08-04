package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.util.List;

/**
 * Folds a conversation into the single prompt the tool workflow reads.
 *
 * <p>The workflow answers one prompt at a time, so continuing a chat with tools
 * means rendering the prior turns into that prompt rather than sending a
 * message list. The transcript uses the same {@code User:} / {@code AI:}
 * convention the chat log stores, so what the model sees matches what an
 * operator reads back.</p>
 *
 * <p><strong>Internal.</strong> This package sits behind
 * {@link MCAgentsProvider}: it is public only because the provider lives in the
 * parent package, and no module outside {@code common} may name it. That
 * boundary is enforced by {@code ArchitectureBoundaryTest}, the same way the
 * storage backends and the workflow client are kept out of reach.</p>
 */
public final class ConversationComposer {

    /**
     * Prevents instantiation: this class is a holder of a static composer.
     */
    private ConversationComposer() {
    }

    /**
     * Renders prior turns and the new message as one prompt.
     *
     * <p>With no history the message is returned unchanged, so a fresh chat
     * behaves exactly like a plain ask.</p>
     *
     * @param history The prior conversation turns, oldest first; may be null or empty.
     * @param message The new user message.
     * @return The composed prompt carrying the conversation context.
     */
    public static String compose(List<MCAgentsProvider.ChatMessage> history, String message) {
        if (history == null || history.isEmpty()) {
            return message;
        }
        StringBuilder conversation = new StringBuilder(
                "Continue this conversation. Use tools when they help answer the latest user message.\n\nConversation so far:\n");
        for (MCAgentsProvider.ChatMessage turn : history) {
            String speaker = "assistant".equals(turn.role()) ? "AI" : "User";
            conversation.append(speaker).append(": ").append(turn.content()).append('\n');
        }
        conversation.append("\nLatest user message:\n").append(message);
        return conversation.toString();
    }
}
