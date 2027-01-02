package io.github.mcpaimon.mcagents.common.workflow;

import io.github.mcengine.mclibs.api.agent.ChatTurn;

import java.util.List;

/** Turns a chat into one prompt, so a continued chat can use the same workflow and tools. */
final class ConversationComposer {

    private ConversationComposer() {
    }

    static String compose(List<ChatTurn> history, String message) {
        if (history.isEmpty()) {
            return message;
        }
        StringBuilder conversation = new StringBuilder(
                "Continue this conversation. Use tools when they help answer the latest user message. Earlier requests were already handled: do none of them again unless the latest message asks for it.\n\nConversation so far:\n");
        for (ChatTurn turn : history) {
            String speaker = "assistant".equals(turn.role()) ? "AI" : "User";
            conversation.append(speaker).append(": ").append(turn.content()).append('\n');
        }
        return conversation.append("\nLatest user message:\n").append(message).toString();
    }
}
