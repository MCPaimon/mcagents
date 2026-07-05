package io.github.mcpaimon.bukkit.manager;

import io.github.mcpaimon.common.MCAgentsProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Holds the in-memory conversation of every active AI chat session (players and the console),
 * so each new message continues the same conversation, and persists the transcript as a chat
 * log when the session ends.
 */
public class ChatMemoryManager {

    /**
     * The central provider used to persist the session transcript as a chat log.
     */
    private final MCAgentsProvider provider;

    /**
     * Plugin logger for reporting failed log saves.
     */
    private final Logger logger;

    /**
     * The ongoing conversation per session UUID (a player's UUID or the console UUID).
     */
    private final Map<UUID, Conversation> conversations = new ConcurrentHashMap<>();

    /**
     * @param provider The central provider used to persist chat logs.
     * @param logger   The plugin logger for reporting failed log saves.
     */
    public ChatMemoryManager(MCAgentsProvider provider, Logger logger) {
        this.provider = provider;
        this.logger = logger;
    }

    /**
     * Returns the prior turns of a session, oldest first.
     *
     * @param sessionId The session UUID.
     * @return The recorded turns; empty when the conversation just started.
     */
    public List<MCAgentsProvider.ChatMessage> history(UUID sessionId) {
        Conversation conversation = conversations.get(sessionId);
        return conversation == null ? List.of() : conversation.snapshot();
    }

    /**
     * Records one exchange (the user's message and the AI's reply) with its token usage.
     *
     * @param sessionId   The session UUID.
     * @param platformId  The platform the exchange ran on (kept for the final log entry).
     * @param modelId     The model the exchange ran on (kept for the final log entry).
     * @param userMessage The message the user sent.
     * @param aiReply     The AI's reply.
     * @param totalTokens The total tokens the exchange consumed.
     */
    public void recordExchange(UUID sessionId, int platformId, String modelId, String userMessage, String aiReply, int totalTokens) {
        Conversation conversation = conversations.computeIfAbsent(sessionId, id -> new Conversation(platformId, modelId));
        conversation.append(userMessage, aiReply, totalTokens);
    }

    /**
     * Ends a session: persists the accumulated transcript as a chat log and clears the memory.
     * Safe to call for sessions that never exchanged a message.
     *
     * @param accountType The account type owning the session ({@code player} or {@code console}).
     * @param sessionId   The session UUID.
     */
    public void endSession(String accountType, UUID sessionId) {
        Conversation conversation = conversations.remove(sessionId);
        if (conversation == null || !conversation.hasHistory()) {
            return;
        }
        this.provider.insertLog(
                accountType,
                sessionId.toString(),
                conversation.getPlatformId(),
                conversation.getModelId(),
                conversation.transcript(),
                conversation.getTotalTokens()
        ).exceptionally(throwable -> {
            this.logger.warning("Failed to save AI chat log for session " + sessionId + ": " + throwable.getMessage());
            return null;
        });
    }

    /**
     * One session's conversation state. Methods are synchronized because async AI callbacks
     * append turns while command and event threads read them.
     */
    private static final class Conversation {
        private final int platformId;
        private final String modelId;
        private final List<MCAgentsProvider.ChatMessage> turns = new ArrayList<>();
        private int totalTokens;

        private Conversation(int platformId, String modelId) {
            this.platformId = platformId;
            this.modelId = modelId;
        }

        private synchronized void append(String userMessage, String aiReply, int tokens) {
            turns.add(new MCAgentsProvider.ChatMessage("user", userMessage));
            turns.add(new MCAgentsProvider.ChatMessage("assistant", aiReply));
            totalTokens += tokens;
        }

        private synchronized List<MCAgentsProvider.ChatMessage> snapshot() {
            return List.copyOf(turns);
        }

        private synchronized boolean hasHistory() {
            return !turns.isEmpty();
        }

        private synchronized String transcript() {
            StringBuilder history = new StringBuilder();
            for (MCAgentsProvider.ChatMessage turn : turns) {
                if ("assistant".equals(turn.role())) {
                    history.append("AI: ").append(turn.content()).append("\n\n");
                } else {
                    history.append("User: ").append(turn.content()).append("\n");
                }
            }
            return history.toString().trim();
        }

        private synchronized int getTotalTokens() {
            return totalTokens;
        }

        private int getPlatformId() {
            return platformId;
        }

        private String getModelId() {
            return modelId;
        }
    }
}
