package io.github.mcpaimon.mcagents.common.central;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.common.account.AccountStore;
import io.github.mcpaimon.mcagents.common.account.ApiKeyResolver;
import io.github.mcpaimon.mcagents.common.workflow.AgentRunner;

import java.util.concurrent.CompletableFuture;

/** Asks the central server's agent for a caller, on the caller's own key and model. */
public final class GlobalQuestions {

    private final GlobalAgent agent;
    private final ProviderSettings settings;
    private final AccountStore accounts;
    private final ApiKeyResolver keys;

    /**
     * Creates the questions.
     *
     * @param agent    The agent; null when the storage is not the central server.
     * @param settings The API address.
     * @param accounts The model of each caller.
     * @param keys     The key each caller spends.
     */
    public GlobalQuestions(GlobalAgent agent, ProviderSettings settings, AccountStore accounts, ApiKeyResolver keys) {
        this.agent = agent;
        this.settings = settings;
        this.accounts = accounts;
        this.keys = keys;
    }

    /** {@return whether there is an agent to ask} */
    public boolean available() {
        return this.agent != null;
    }

    /**
     * Asks a question.
     *
     * @param caller      Who asks and pays.
     * @param question    The question.
     * @param includeLogs Whether the answer may use the log of the whole network.
     * @return A future holding the answer with its sources, or a text starting
     *         with {@code Error}. It fails when there is no agent to ask or the
     *         caller is not a valid account.
     */
    public CompletableFuture<String> ask(ToolCaller caller, String question, boolean includeLogs) {
        if (!available()) {
            return CompletableFuture.failedFuture(new IllegalStateException("There is no central server to ask."));
        }
        String apiUrl = this.settings.isCustomUrl() ? this.settings.url() : null;
        return this.keys.resolve(caller).thenCompose(key -> key.isBlank()
                ? CompletableFuture.completedFuture("Error: " + AgentRunner.NO_KEY)
                : this.accounts.model(caller).thenCompose(model -> this.agent.ask(question, key, model, apiUrl, includeLogs)));
    }
}
