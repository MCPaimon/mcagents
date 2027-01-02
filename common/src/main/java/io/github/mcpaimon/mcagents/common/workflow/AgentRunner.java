package io.github.mcpaimon.mcagents.common.workflow;

import io.github.mcengine.mclibs.api.agent.AgentCredential;
import io.github.mcengine.mclibs.api.agent.AgentReply;
import io.github.mcengine.mclibs.api.agent.AgentRequest;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.Modality;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.api.database.AgentLimit;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.api.database.AiPlatform;
import io.github.mcpaimon.mcagents.common.AiPlatforms;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.common.account.AccountStore;
import io.github.mcpaimon.mcagents.common.account.ServerAccess;
import io.github.mcpaimon.mcagents.common.account.Spending;
import io.github.mcpaimon.mcagents.common.client.CodeBlocks;
import io.github.mcpaimon.mcagents.common.client.ModelAccess;
import io.github.mcpaimon.mcagents.common.client.ModelClient;
import io.github.mcpaimon.mcagents.common.client.ModelReply;
import io.github.mcpaimon.mcagents.common.client.PlainAnswer;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Answers requests: finds the key that pays and the limits of the caller, then runs a master. */
public final class AgentRunner {

    /** What is read about a request before the first AI call. */
    private record Terms(ModelAccess access, AgentMode mode, Map<AgentLimit, Integer> limits, ProviderSettings settings) {
    }

    private final ProviderSettings settings;
    private final ModelClient client;
    private final AiPlatforms platforms;
    private final AccountStore accounts;
    private final Spending spending;
    private final ServerAccess server;
    private final ToolRegistry tools;
    private final AgentWorkflow workflow;
    private final Function<ToolCaller, String> guard;

    /**
     * Creates the runner.
     *
     * @param settings   The limits and models.
     * @param client     The client of the AI calls.
     * @param platforms  The provider of each model.
     * @param accounts   The mode and the limits of each account.
     * @param spending   The key and the model of each caller.
     * @param server     The key of the server.
     * @param tools      The registered tools.
     * @param categories The registered categories.
     * @param guard      The rules a caller is held to, blank for one who is trusted.
     */
    public AgentRunner(ProviderSettings settings, ModelClient client, AiPlatforms platforms, AccountStore accounts,
                       Spending spending, ServerAccess server, ToolRegistry tools, CategoryRegistry categories, Function<ToolCaller, String> guard) {
        this.settings = settings;
        this.client = client;
        this.platforms = platforms;
        this.accounts = accounts;
        this.spending = spending;
        this.server = server;
        this.tools = tools;
        this.workflow = new AgentWorkflow(client, tools, categories);
        this.guard = guard;
    }

    /**
     * Finds what a caller's request would run on.
     *
     * @param caller The caller.
     * @return A future holding the model and whether a key pays for it; empty
     *         when the caller has no model.
     */
    public CompletableFuture<Optional<AgentCredential>> resolveCredential(ToolCaller caller) {
        return this.spending.model(caller).thenCompose(model -> model.isBlank()
                ? CompletableFuture.completedFuture(Optional.empty())
                : this.platforms.resolve(model).thenCompose(target -> this.spending.hasKey(caller, target.platform()))
                        .thenApply(paid -> Optional.of(new AgentCredential(model, paid))));
    }

    /**
     * Tells whether a caller has a key to spend at a provider.
     *
     * @param caller   The caller.
     * @param provider The name of the provider; blank for OpenRouter.
     * @return A future holding false when there is none. It fails when there is no such provider.
     */
    public CompletableFuture<Boolean> hasKey(ToolCaller caller, String provider) {
        return this.platforms.named(provider).thenCompose(platform -> this.spending.hasKey(caller, platform));
    }

    /**
     * Words what a caller without a key is told.
     *
     * @param platform The provider the key is missing for.
     * @return The text.
     */
    public static String noKey(AiPlatform platform) {
        return "No API key for " + platform.name() + " found. Store one with /agents token set"
                + (platform.isOpenRouter() ? "." : " " + platform.name() + ".");
    }

    /**
     * Answers a request.
     *
     * @param request The request.
     * @return A future holding the answer. It fails when there is no key or the
     *         AI could not answer. Completing or cancelling it stops the agents.
     */
    public CompletableFuture<AgentReply> send(AgentRequest request) {
        AtomicBoolean over = new AtomicBoolean();
        CompletableFuture<AgentReply> answer = terms(request).thenCompose(terms -> {
            AgentTask session = new AgentTask(terms.access(), request.caller(), terms.mode(),
                    ConversationComposer.compose(request.history(), request.prompt()), this.tools.withGeneral(request.tools()), List.of(),
                    terms.limits().get(AgentLimit.ITERATIONS), request.followUps(), over::get);
            int slaves = terms.limits().get(AgentLimit.SLAVES);
            CompletableFuture<ModelReply<String>> written = slaves == 0 ? this.workflow.run(session)
                    : new MasterAgent(this.client, this.workflow, terms.settings(), session, slaves, safe(request.progress())).run();
            return written.thenApply(reply -> new ModelReply<>(readable(reply.data(), terms, request.caller()), reply.usage()));
        }).thenApply(reply -> new AgentReply(reply.data(), reply.usage().prompt(), reply.usage().completion(),
                reply.usage().total()));
        answer.whenComplete((reply, error) -> over.set(true));
        return answer;
    }

    /** The server may have asked for JSON, a player never wants any. */
    private static String readable(String answer, Terms terms, ToolCaller caller) {
        String plain = caller.isServer() ? answer : PlainAnswer.of(answer);
        return terms.access().isGuarded() ? CodeBlocks.remove(plain) : plain;
    }

    private CompletableFuture<Terms> terms(AgentRequest request) {
        return this.platforms.resolve(request.model()).thenCompose(target -> {
            Supplier<CompletableFuture<String>> recheck = recheck(request, target.platform());
            CompletableFuture<String> key = request.token().isBlank()
                    ? recheck.get() : CompletableFuture.completedFuture(request.token());
            return key.thenCompose(paying -> paying.isBlank()
                    ? CompletableFuture.failedFuture(new IllegalStateException(noKey(target.platform())))
                    : this.accounts.mode(request.caller()).thenCompose(mode -> this.accounts.limits(request.caller())
                            .thenCombine(modelsOf(target.platform()), (limits, models) -> new Terms(
                                    access(target, paying, recheck, request.caller()), mode, limits, this.settings.withModels(models)))));
        });
    }

    /** Reads the key of a request from the storage. A key that a plugin named stays, unless it is the one of the server. */
    private Supplier<CompletableFuture<String>> recheck(AgentRequest request, AiPlatform platform) {
        if (request.token().isBlank()) {
            return () -> this.spending.key(request.caller(), platform);
        }
        return request.token().equals(this.server.key()) ? () -> this.spending.key(ToolCaller.SERVER, platform)
                : () -> CompletableFuture.completedFuture(request.token());
    }

    private ModelAccess access(AiPlatforms.Target target, String key, Supplier<CompletableFuture<String>> recheck, ToolCaller caller) {
        return new ModelAccess(target.platform().url(), target.model(), key, recheck, this.guard.apply(caller));
    }

    /** The configured models of one provider, as it names them. A key works at one provider only. */
    private CompletableFuture<Map<Modality, String>> modelsOf(AiPlatform platform) {
        Map<Modality, CompletableFuture<AiPlatforms.Target>> targets = new EnumMap<>(Modality.class);
        this.settings.models().forEach((modality, model) -> targets.put(modality, this.platforms.resolve(model)));
        return CompletableFuture.allOf(targets.values().toArray(CompletableFuture[]::new)).thenApply(done -> {
            Map<Modality, String> models = new EnumMap<>(Modality.class);
            targets.forEach((modality, target) -> {
                if (target.join().platform().id() == platform.id()) {
                    models.put(modality, target.join().model());
                }
            });
            return models;
        });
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
        return this.spending.model(caller).thenCompose(this.platforms::resolve)
                .thenCompose(target -> this.spending.key(caller, target.platform())
                        .thenApply(key -> access(target, key, () -> this.spending.key(caller, target.platform()), caller)))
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
