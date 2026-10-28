package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIActiveSession;
import io.github.mcpaimon.mcagents.common.central.CentralBrainClient;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * The second brain: the central server's own agent, which can search the
 * network's knowledge store and the web.
 *
 * <p>It exists only when {@code database.type} is {@code central}; otherwise
 * it holds no client and every question is answered with an error. The
 * caller's own key and model travel with the question, and a custom
 * {@code openrouter.url} goes too, so the central agent spends the key where
 * it is valid.</p>
 *
 * <p><strong>Internal.</strong> This package sits behind
 * {@link io.github.mcpaimon.mcagents.common.MCAgentsProvider}: it is public only
 * because the provider lives in the parent package, and no module outside
 * {@code common} may name it. That boundary is enforced by
 * {@code ArchitectureBoundaryTest}, the same way the storage backends and the
 * workflow client are kept out of reach.</p>
 */
public final class GlobalAgent {

    /**
     * The client for the central server's agent, or null when there is none.
     */
    private final CentralBrainClient brain;

    /**
     * Accounts, for the caller's selected model and the default one.
     */
    private final AccountManager accounts;

    /**
     * The platform resolver, for a custom {@code openrouter.url}.
     */
    private final PlatformResolver platforms;

    /**
     * Builds the gateway.
     *
     * @param brain     The client for the central agent; null when {@code database.type} is not {@code central}.
     * @param accounts  Accounts, for the caller's model.
     * @param platforms The platform resolver, for a custom URL.
     */
    public GlobalAgent(CentralBrainClient brain, AccountManager accounts, PlatformResolver platforms) {
        this.brain = brain;
        this.accounts = accounts;
        this.platforms = platforms;
    }

    /**
     * Reports whether the central agent can be asked.
     *
     * @return True when a client is present.
     */
    public boolean isAvailable() {
        return this.brain != null;
    }

    /**
     * Hands a question to the central agent.
     *
     * @param question The question, in plain language.
     * @param account  The account the calling prompt runs as, carrying its plain text key.
     * @return The central agent's answer with its sources, or a line starting with {@code Error:}.
     */
    public CompletableFuture<String> ask(String question, AIAccount account) {
        CentralBrainClient client = this.brain;
        if (client == null) {
            return CompletableFuture.completedFuture("Error: ask_global needs database.type: central.");
        }
        if (question == null || question.isBlank()) {
            return CompletableFuture.completedFuture("Error: Provide a 'question'.");
        }
        if (account == null || account.token() == null || account.token().isBlank()) {
            return CompletableFuture.completedFuture(PromptDispatcher.MISSING_TOKEN_ERROR);
        }
        return this.accounts.getActiveSession(account.accountType(), account.accountUuid())
                .exceptionally(e -> Optional.empty())
                .thenCompose(session -> client.ask(
                        question.trim(),
                        account.token(),
                        session.map(AIActiveSession::modelId).orElseGet(this.accounts::getDefaultModel),
                        this.platforms.isCustomUrl() ? this.platforms.getUrl() : null));
    }
}
