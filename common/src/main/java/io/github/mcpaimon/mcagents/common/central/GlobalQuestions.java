package io.github.mcpaimon.mcagents.common.central;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.AiPlatforms;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.common.account.AccountStore;
import io.github.mcpaimon.mcagents.common.account.ApiKeyResolver;
import io.github.mcpaimon.mcagents.common.workflow.AgentRunner;

import java.util.concurrent.CompletableFuture;

/** Asks the central server's agent for a caller, on the caller's own key and model. */
public final class GlobalQuestions {

    private final GlobalAgent agent;
    private final AiPlatforms platforms;
    private final AccountStore accounts;
    private final ApiKeyResolver keys;

    /**
     * Creates the questions.
     *
     * @param agent    The agent; null when the storage is not the central server.
     * @param platforms The provider of each model.
     * @param accounts The model of each caller.
     * @param keys     The key each caller spends.
     */
    public GlobalQuestions(GlobalAgent agent, AiPlatforms platforms, AccountStore accounts, ApiKeyResolver keys) {
        this.agent = agent;
        this.platforms = platforms;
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
        return this.accounts.model(caller).thenCompose(this.platforms::resolve).thenCompose(target ->
                this.keys.resolve(caller, target.platform()).thenCompose(key -> key.isBlank()
                        ? CompletableFuture.completedFuture("Error: " + AgentRunner.noKey(target.platform()))
                        : this.agent.ask(question, key, target.model(), apiUrl(target), includeLogs)));
    }

    private static String apiUrl(AiPlatforms.Target target) {
        String url = target.platform().url();
        return ProviderSettings.DEFAULT_URL.equals(url) ? null : url;
    }
}
