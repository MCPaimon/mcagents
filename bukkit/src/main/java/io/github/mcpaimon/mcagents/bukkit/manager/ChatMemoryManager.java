package io.github.mcpaimon.mcagents.bukkit.manager;

import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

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
     * Constructs the memory.
     *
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
        /**
         * The platform answering this conversation, fixed when it started.
         */
        private final int platformId;
        /**
         * The model answering this conversation, fixed when it started.
         */
        private final String modelId;
        /**
         * Every turn so far, oldest first, alternating user message and AI
         * reply.
         */
        private final List<MCAgentsProvider.ChatMessage> turns = new ArrayList<>();
        /**
         * The tokens this conversation has consumed in total, written to the
         * log when the session ends.
         */
        private int totalTokens;

        /**
         * Starts a conversation against one platform and model.
         *
         * @param platformId The platform that answers it.
         * @param modelId    The model that answers it.
         */
        private Conversation(int platformId, String modelId) {
            this.platformId = platformId;
            this.modelId = modelId;
        }

        /**
         * Records one exchange and its token cost.
         *
         * @param userMessage The message the account sent.
         * @param aiReply     The reply the AI gave.
         * @param tokens      The tokens the exchange consumed.
         */
        private synchronized void append(String userMessage, String aiReply, int tokens) {
            turns.add(new MCAgentsProvider.ChatMessage("user", userMessage));
            turns.add(new MCAgentsProvider.ChatMessage("assistant", aiReply));
            totalTokens += tokens;
        }

        /**
         * Copies the turns so far, so a caller can read them while the
         * conversation continues.
         *
         * @return An immutable copy of the turns, oldest first.
         */
        private synchronized List<MCAgentsProvider.ChatMessage> snapshot() {
            return List.copyOf(turns);
        }

        /**
         * Reports whether anything has been said yet, which decides if a log
         * is worth writing.
         *
         * @return True once the conversation has at least one turn.
         */
        private synchronized boolean hasHistory() {
            return !turns.isEmpty();
        }

        /**
         * Renders the conversation as the plain text the log stores.
         *
         * @return The transcript, with each turn on its own labelled line.
         */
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

        /**
         * Gets the tokens consumed so far.
         *
         * @return The running total.
         */
        private synchronized int getTotalTokens() {
            return totalTokens;
        }

        /**
         * Gets the platform answering this conversation.
         *
         * @return The platform id.
         */
        private int getPlatformId() {
            return platformId;
        }

        /**
         * Gets the model answering this conversation.
         *
         * @return The model identifier.
         */
        private String getModelId() {
            return modelId;
        }
    }
}
