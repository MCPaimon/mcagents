package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.AIResponse;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.ChatMessage;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.IAIWorkflowClient;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.tools.agent.MODALITY;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/**
 * The staged funnel that turns a prompt into an answer.
 *
 * <p>Every prompt is answered by a manager and the agents it spawns: a fresh
 * {@link AgentManager} per session hands each piece of the work to an agent,
 * and each agent runs the funnel below on its own task. The manager never
 * runs the funnel itself.</p>
 *
 * <p>For an agent, answering is not one call but a loop: the AI picks categories, then the
 * tools in them are narrowed by name and description, then the finalists are
 * sent with their full schemas so it can produce concrete calls, and the
 * results feed back in until it stops asking for tools. Only then is a summary
 * written. That loop is {@link AgentWorkflow}; this class holds the
 * workflow's configuration, starts a manager per session, and answers the
 * single-call paths, so the provider stays a facade that resolves who is
 * asking and hands the work over.</p>
 *
 * <p>The engine reads the tool and category registries rather than owning
 * them, so the same loop serves a full prompt and a tool-restricted one.</p>
 *
 * <p><strong>Internal.</strong> This package sits behind
 * {@link io.github.mcpaimon.mcagents.common.MCAgentsProvider}: it is public only
 * because the provider lives in the parent package, and no module outside
 * {@code common} may name it. That boundary is enforced by
 * {@code ArchitectureBoundaryTest}, the same way the storage backends and the
 * workflow client are kept out of reach.</p>
 */
public final class AIWorkflowEngine {

    /**
     * The client every call to OpenRouter is issued through.
     */
    private final IAIWorkflowClient client;

    /**
     * The loop each agent runs on its task.
     */
    private final AgentWorkflow agentWorkflow;

    /**
     * The maximum number of iterations of a manager's loop,
     * {@link Integer#MAX_VALUE} when it runs until it finishes.
     */
    private final int maxIterations;

    /**
     * The model each non-text modality runs on, supplied from
     * {@code agents.{modality}}.
     */
    private final Map<MODALITY, String> modalityModels = new ConcurrentHashMap<>();

    /**
     * Seconds an agent may work before the manager gets a timeout report
     * instead of its answer; zero or less waits for ever.
     */
    private volatile int workerTimeoutSeconds = DEFAULT_WORKER_TIMEOUT_SECONDS;

    /**
     * The worker timeout used until one is configured.
     */
    public static final int DEFAULT_WORKER_TIMEOUT_SECONDS = 120;

    /**
     * Builds the engine.
     *
     * @param client        The client every AI call is issued through.
     * @param tools         The registry the funnel selects and runs tools from.
     * @param categories    The registry the funnel selects categories from.
     * @param maxIterations The maximum number of iterations per loop;
     *                      {@link Integer#MAX_VALUE} runs until finish_task.
     */
    public AIWorkflowEngine(IAIWorkflowClient client, ToolRegistry tools, CategoryRegistry categories, int maxIterations) {
        this.client = client;
        this.maxIterations = maxIterations;
        this.agentWorkflow = new AgentWorkflow(client, tools, categories, maxIterations);
    }

    /**
     * Sets the model one modality's agents run on.
     *
     * @param modality The modality key, such as {@code embeddings}; unknown keys are ignored.
     * @param modelId  The model; blank clears it, so the caller's model is used.
     */
    public void setModalityModel(String modality, String modelId) {
        MODALITY key = MODALITY.fromKey(modality);
        if (key == null) {
            return;
        }
        if (modelId == null || modelId.isBlank()) {
            this.modalityModels.remove(key);
        } else {
            this.modalityModels.put(key, modelId.trim());
        }
    }

    /**
     * Sets how long an agent may work before the manager gets a timeout report
     * instead of its answer.
     *
     * @param seconds The timeout in seconds; zero or less waits for ever.
     */
    public void setWorkerTimeout(int seconds) {
        this.workerTimeoutSeconds = seconds;
    }

    /**
     * Answers a prompt with a manager whose agents use the full funnel,
     * choosing categories and tools for themselves.
     *
     * @param platform    The platform to call.
     * @param modelId     The model to call.
     * @param account     The account whose token authorizes the calls.
     * @param prompt      The prompt being answered.
     * @param interceptor A function to modify tool results before the summary; may be null.
     * @return A future completing with the answer and the tokens the whole workflow spent.
     */
    public CompletableFuture<AIResponse> run(AIPlatform platform, String modelId, AIAccount account, String prompt,
                                      BiFunction<AIAccount, String, String> interceptor) {
        return run(platform, modelId, account, prompt, interceptor, null);
    }

    /**
     * Answers a prompt with a manager whose agents use the full funnel, and
     * reports its progress as it goes.
     *
     * @param platform    The platform to call.
     * @param modelId     The model to call.
     * @param account     The account whose token authorizes the calls.
     * @param prompt      The prompt being answered.
     * @param interceptor A function to modify tool results before the summary; may be null.
     * @param progress    Receives the manager's progress reports; may be null.
     * @return A future completing with the answer and the tokens the whole workflow spent.
     */
    public CompletableFuture<AIResponse> run(AIPlatform platform, String modelId, AIAccount account, String prompt,
                                      BiFunction<AIAccount, String, String> interceptor, Consumer<String> progress) {
        return newManager(platform, modelId, account, prompt, null, interceptor, progress).run();
    }

    /**
     * Answers a prompt using only the tools the caller supplied, skipping
     * category selection entirely.
     *
     * <p>The supplied tools need not be registered, which is what lets the
     * automated tester exercise another plugin's tools in isolation.</p>
     *
     * @param platform      The platform to call.
     * @param modelId       The model to call.
     * @param account       The account whose token authorizes the calls.
     * @param prompt        The prompt being answered.
     * @param providedTools The exact tools the AI may choose from.
     * @param interceptor   A function to modify tool results before the summary; may be null.
     * @return A future completing with the answer and the tokens the whole workflow spent.
     */
    public CompletableFuture<AIResponse> runWithTools(AIPlatform platform, String modelId, AIAccount account, String prompt,
                                               List<AITool> providedTools, BiFunction<AIAccount, String, String> interceptor) {
        return runWithTools(platform, modelId, account, prompt, providedTools, interceptor, null);
    }

    /**
     * Answers a prompt with a manager whose agents may use only the tools the
     * caller supplied, and reports its progress as it goes.
     *
     * @param platform      The platform to call.
     * @param modelId       The model to call.
     * @param account       The account whose token authorizes the calls.
     * @param prompt        The prompt being answered.
     * @param providedTools The exact tools the agents may choose from.
     * @param interceptor   A function to modify tool results before the summary; may be null.
     * @param progress      Receives the manager's progress reports; may be null.
     * @return A future completing with the answer and the tokens the whole workflow spent.
     */
    public CompletableFuture<AIResponse> runWithTools(AIPlatform platform, String modelId, AIAccount account, String prompt,
                                               List<AITool> providedTools, BiFunction<AIAccount, String, String> interceptor,
                                               Consumer<String> progress) {
        List<AITool> tools = (providedTools == null) ? List.of() : List.copyOf(providedTools);
        return newManager(platform, modelId, account, prompt, tools, interceptor, progress).run();
    }

    /**
     * Runs one agent's funnel on its task, for the manager that spawned it.
     *
     * @param platform      The platform to call.
     * @param modelId       The model the agent runs on.
     * @param account       The account whose token authorizes the calls.
     * @param prompt        The agent's prompt, carrying its task.
     * @param providedTools The tools the agent is limited to, or null for the full funnel.
     * @param interceptor   A function to modify tool results before the summary; may be null.
     * @return A future completing with the agent's answer and the tokens it spent.
     */
    CompletableFuture<AIResponse> runAgent(AIPlatform platform, String modelId, AIAccount account, String prompt,
                                           List<AITool> providedTools, BiFunction<AIAccount, String, String> interceptor) {
        return this.agentWorkflow.run(platform, modelId, account, prompt, providedTools, interceptor);
    }

    /**
     * Builds the manager of a new session.
     */
    private AgentManager newManager(AIPlatform platform, String modelId, AIAccount account, String prompt,
                                    List<AITool> providedTools, BiFunction<AIAccount, String, String> interceptor,
                                    Consumer<String> progress) {
        return new AgentManager(this, this.client, platform, modelId, account, prompt, providedTools, interceptor,
                progress, this.maxIterations, this.modalityModels, this.workerTimeoutSeconds);
    }

    /**
     * Continues a multi-turn conversation in a single call, without the tool
     * funnel.
     *
     * @param platform The platform to call.
     * @param modelId  The model to call.
     * @param account  The account whose token authorizes the call.
     * @param history  The prior conversation turns, oldest first.
     * @param message  The new user message continuing the conversation.
     * @return A future completing with the AI's reply.
     */
    public CompletableFuture<AIResponse> continueChat(AIPlatform platform, String modelId, AIAccount account,
                                               List<ChatMessage> history, String message) {
        return this.client.continueChat(platform, modelId, account, history, message);
    }

    /**
     * Asks the AI which of the candidate tools fit a prompt, in one cheap call
     * that sends only their names and descriptions.
     *
     * <p>Anything the AI invents is dropped and candidate order is preserved,
     * so the caller gets back a subset of what it offered and nothing else.</p>
     *
     * @param platform   The platform to call.
     * @param modelId    The model to call.
     * @param account    The account whose token authorizes the call.
     * @param prompt     The prompt the candidates are matched against.
     * @param candidates The tools to consider.
     * @return A future completing with the names of the fitting tools, in candidate order.
     */
    public CompletableFuture<List<String>> suggestTools(AIPlatform platform, String modelId, AIAccount account,
                                                 String prompt, List<AITool> candidates) {
        return this.client.selectTools(platform, modelId, account, prompt, candidates).thenApply(result -> {
            List<String> selected = result.data();
            if (selected == null || selected.isEmpty()) {
                return Collections.<String>emptyList();
            }
            // Keep candidate order and drop anything the AI invented.
            List<String> fitting = new ArrayList<>();
            for (AITool candidate : candidates) {
                if (selected.contains(candidate.getName())) {
                    fitting.add(candidate.getName());
                }
            }
            return fitting;
        });
    }
}
