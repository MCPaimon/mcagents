package io.github.mcpaimon.mcagents.common.workflow;

import io.github.mcengine.mclibs.api.agent.AgentCredential;
import io.github.mcengine.mclibs.api.agent.AgentReply;
import io.github.mcengine.mclibs.api.agent.AgentRequest;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.common.account.AccountStore;
import io.github.mcpaimon.mcagents.common.account.ApiKeyResolver;
import io.github.mcpaimon.mcagents.common.client.ModelAccess;
import io.github.mcpaimon.mcagents.common.client.ModelClient;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Answers requests: finds the key that pays, then runs a manager agent. */
public final class AgentRunner {

    /** What a caller without a key is told. */
    public static final String NO_KEY = "No API token found. Please register your token first.";

    private final ProviderSettings settings;
    private final ModelClient client;
    private final AccountStore accounts;
    private final ApiKeyResolver keys;
    private final ToolRegistry tools;
    private final AgentWorkflow workflow;

    /**
     * Creates the runner.
     *
     * @param settings   The API address, limits and models.
     * @param client     The client of the AI calls.
     * @param accounts   The selected model of each account.
     * @param keys       The key each caller spends.
     * @param tools      The registered tools.
     * @param categories The registered categories.
     */
    public AgentRunner(ProviderSettings settings, ModelClient client, AccountStore accounts, ApiKeyResolver keys,
                       ToolRegistry tools, CategoryRegistry categories) {
        this.settings = settings;
        this.client = client;
        this.accounts = accounts;
        this.keys = keys;
        this.tools = tools;
        this.workflow = new AgentWorkflow(client, tools, categories, settings.maxIterations());
    }

    /**
     * Finds what a caller's request would run on.
     *
     * @param caller The caller.
     * @return A future holding the model and whether a key pays for it; empty
     *         when the caller has no model.
     */
    public CompletableFuture<Optional<AgentCredential>> resolveCredential(ToolCaller caller) {
        return this.accounts.model(caller).thenCompose(model -> model.isBlank()
                ? CompletableFuture.completedFuture(Optional.empty())
                : this.keys.resolve(caller).thenApply(key -> Optional.of(new AgentCredential(model, !key.isBlank()))));
    }

    /**
     * Answers a request.
     *
     * @param request The request.
     * @return A future holding the answer. It fails when there is no key or the
     *         AI could not answer. Completing or cancelling it stops the agents.
     */
    public CompletableFuture<AgentReply> send(AgentRequest request) {
        CompletableFuture<String> key = request.token().isBlank()
                ? this.keys.resolve(request.caller()) : CompletableFuture.completedFuture(request.token());
        AtomicBoolean over = new AtomicBoolean();
        CompletableFuture<AgentReply> answer = key.thenCompose(paying -> {
            if (paying.isBlank()) {
                return CompletableFuture.failedFuture(new IllegalStateException(NO_KEY));
            }
            AgentTask session = new AgentTask(new ModelAccess(this.settings.url(), request.model(), paying),
                    request.caller(), ConversationComposer.compose(request.history(), request.prompt()), request.tools(),
                    over::get);
            return new AgentManager(this.client, this.workflow, this.settings, session, safe(request.progress())).run();
        }).thenApply(reply -> new AgentReply(reply.data(), reply.usage().prompt(), reply.usage().completion(),
                reply.usage().total()));
        answer.whenComplete((reply, error) -> over.set(true));
        return answer;
    }

    /**
     * Asks the AI which registered tools a saved prompt may need besides its own.
     *
     * @param caller Who the prompt is for; only tools it may use are suggested.
     * @param prompt The prompt.
     * @return A future holding the tool names, empty when the AI could not be asked.
     */
    public CompletableFuture<List<String>> suggestTools(ToolCaller caller, SavedPrompt prompt) {
        List<AgentTool> candidates = this.tools.usable(this.tools.all(), caller).stream()
                .filter(tool -> !prompt.tools().contains(tool.getName())).toList();
        if (candidates.isEmpty()) {
            return CompletableFuture.completedFuture(List.of());
        }
        return this.accounts.model(caller).thenCombine(this.keys.resolve(caller),
                        (model, key) -> new ModelAccess(this.settings.url(), model, key))
                .thenCompose(access -> access.key().isBlank() || access.model().isBlank()
                        ? CompletableFuture.completedFuture(List.<String>of())
                        : this.client.selectTools(access, prompt.prompt(), candidates).thenApply(picked -> candidates.stream()
                                .map(AgentTool::getName).filter(picked.data()::contains).toList()))
                .exceptionally(error -> List.of());
    }

    /** A report the caller could not show is not a reason to stop working. */
    private static Consumer<String> safe(Consumer<String> progress) {
        return report -> {
            try {
                progress.accept(report);
            } catch (RuntimeException ignored) {
                // The next report may get through.
            }
        };
    }
}
