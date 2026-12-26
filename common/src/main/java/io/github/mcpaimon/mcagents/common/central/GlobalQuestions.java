package io.github.mcpaimon.mcagents.common.central;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.AiPlatforms;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.common.account.Spending;
import io.github.mcpaimon.mcagents.common.workflow.AgentRunner;

import java.util.concurrent.CompletableFuture;

/** Asks the central server's agent for a caller, on the caller's own key and model. */
public final class GlobalQuestions {

    private final GlobalAgent agent;
    private final AiPlatforms platforms;
    private final Spending spending;

    /**
     * Creates the questions.
     *
     * @param agent    The agent; null when the storage is not the central server.
     * @param platforms The provider of each model.
     * @param spending The key and the model of each caller.
     */
    public GlobalQuestions(GlobalAgent agent, AiPlatforms platforms, Spending spending) {
        this.agent = agent;
        this.platforms = platforms;
        this.spending = spending;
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
        return this.spending.model(caller).thenCompose(this.platforms::resolve).thenCompose(target ->
                this.spending.key(caller, target.platform()).thenCompose(key -> key.isBlank()
                        ? CompletableFuture.completedFuture("Error: " + AgentRunner.noKey(target.platform()))
                        : this.agent.ask(question, key, target.model(), apiUrl(target), includeLogs)));
    }

    private static String apiUrl(AiPlatforms.Target target) {
        String url = target.platform().url();
        return ProviderSettings.DEFAULT_URL.equals(url) ? null : url;
    }
}
