package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.AIResponse;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.ChatMessage;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.IAIWorkflowClient;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.ToolCall;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.tools.agent.FinishTaskTool;
import io.github.mcpaimon.mcagents.tools.agent.MODALITY;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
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
 * written. That whole conversation lives here, so the provider stays a facade
 * that resolves who is asking and hands the work over.</p>
 *
 * <p>This class is the only thing that talks to the workflow client, and it
 * reads the tool and category registries rather than owning them, so the same
 * loop serves a full prompt and a tool-restricted one.</p>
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
     * The text recorded as the tool results when the AI answered without
     * running anything.
     */
    private static final String NO_TOOLS_USED = "No tools were used.";

    /**
     * The client every call to OpenRouter is issued through.
     */
    private final IAIWorkflowClient client;

    /**
     * The tools the funnel may choose from, and the one place a chosen tool is
     * run.
     */
    private final ToolRegistry tools;

    /**
     * The categories the first stage of the funnel picks from.
     */
    private final CategoryRegistry categories;

    /**
     * The maximum number of iterations of a manager's or an agent's loop,
     * {@link Integer#MAX_VALUE} when they run until they finish.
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
     * The tool an agent calls to end its own loop.
     */
    private final AITool finishTask = new FinishTaskTool();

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
        this.tools = tools;
        this.categories = categories;
        this.maxIterations = maxIterations;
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
        return (providedTools == null)
                ? executeWorkflowLoop(platform, modelId, account, prompt, "", 0, interceptor, 0, 0, 0)
                : executeWorkflowLoopWithTools(platform, modelId, account, prompt, providedTools, "", 0, interceptor, 0, 0, 0);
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

    /**
     * Recursively handles the multi-step workflow allowing the AI to autonomously decide when to stop calling tools.
     */
    private CompletableFuture<AIResponse> executeWorkflowLoop(
            AIPlatform platform, String modelId, AIAccount account, String originalPrompt,
            String accumulatedToolResults, int currentIteration,
            BiFunction<AIAccount, String, String> preSummaryInterceptor,
            int accumulatedPromptTokens, int accumulatedCompletionTokens, int accumulatedTotalTokens) {

        // Force termination if the iteration limit is reached to prevent infinite loops
        if (currentIteration >= this.maxIterations) {
            return finalizeWorkflow(platform, modelId, account, originalPrompt, accumulatedToolResults, preSummaryInterceptor, accumulatedPromptTokens, accumulatedCompletionTokens, accumulatedTotalTokens);
        }

        final String finalDecisionPrompt = decisionPrompt(originalPrompt, accumulatedToolResults);

        // Step 1: AI selects, in a single call, every category relevant to the prompt.
        return this.client.decideCategories(platform, modelId, account, finalDecisionPrompt, this.categories.all()).thenCompose(categoryResult -> {
            List<AITool> categoryTools = new ArrayList<>();
            List<String> selectedCategories = categoryResult.data();

            if (selectedCategories != null && !selectedCategories.isEmpty()) {
                for (AITool tool : this.tools.all()) {
                    boolean hasMatchingCategory = tool.getCategories().stream().anyMatch(selectedCategories::contains);
                    if (hasMatchingCategory) {
                        categoryTools.add(tool);
                    }
                }
            }

            int afterCategoryPromptTokens = accumulatedPromptTokens + categoryResult.promptTokens();
            int afterCategoryCompletionTokens = accumulatedCompletionTokens + categoryResult.completionTokens();
            int afterCategoryTotalTokens = accumulatedTotalTokens + categoryResult.totalTokens();

            // No category matched any tool: nothing to run, so answer directly.
            if (categoryTools.isEmpty()) {
                String finalResults = accumulatedToolResults.isEmpty() ? NO_TOOLS_USED : accumulatedToolResults;
                return finalizeWorkflow(platform, modelId, account, originalPrompt, finalResults, preSummaryInterceptor, afterCategoryPromptTokens, afterCategoryCompletionTokens, afterCategoryTotalTokens);
            }

            // Step 2: Narrow the candidate tools using only their names and descriptions (no JSON
            // schema), so the expensive full tool bodies are only sent for the finalists.
            return this.client.selectTools(platform, modelId, account, finalDecisionPrompt, categoryTools).thenCompose(nameResult -> {
                List<String> selectedNames = nameResult.data();
                List<AITool> selectedTools = new ArrayList<>();
                if (selectedNames != null && !selectedNames.isEmpty()) {
                    for (AITool tool : categoryTools) {
                        if (selectedNames.contains(tool.getName())) {
                            selectedTools.add(tool);
                        }
                    }
                }

                int afterSelectPromptTokens = afterCategoryPromptTokens + nameResult.promptTokens();
                int afterSelectCompletionTokens = afterCategoryCompletionTokens + nameResult.completionTokens();
                int afterSelectTotalTokens = afterCategoryTotalTokens + nameResult.totalTokens();

                // The narrowing found nothing relevant: answer directly instead of sending full bodies.
                if (selectedTools.isEmpty()) {
                    String finalResults = accumulatedToolResults.isEmpty() ? NO_TOOLS_USED : accumulatedToolResults;
                    return finalizeWorkflow(platform, modelId, account, originalPrompt, finalResults, preSummaryInterceptor, afterSelectPromptTokens, afterSelectCompletionTokens, afterSelectTotalTokens);
                }

                // Step 3 (final selection): send the full bodies (name, description, JSON schema) of
                // only the selected tools so the AI can produce concrete tool calls with arguments.
                return this.client.decideTools(platform, modelId, account, finalDecisionPrompt, withFinish(selectedTools)).thenCompose(toolResult -> {
                    List<ToolCall> toolCalls = toolResult.data();

                    int newPromptTokens = afterSelectPromptTokens + toolResult.promptTokens();
                    int newCompletionTokens = afterSelectCompletionTokens + toolResult.completionTokens();
                    int newTotalTokens = afterSelectTotalTokens + toolResult.totalTokens();

                    // Trigger condition: AI decides to stop by not calling any tools
                    if (toolCalls == null || toolCalls.isEmpty()) {
                        String finalResults = accumulatedToolResults.isEmpty() ? NO_TOOLS_USED : accumulatedToolResults;
                        return finalizeWorkflow(platform, modelId, account, originalPrompt, finalResults, preSummaryInterceptor, newPromptTokens, newCompletionTokens, newTotalTokens);
                    }

                    // Step 4: Wait for all tools to finish, accumulate results, and loop so the AI can
                    // decide whether it still needs more categories or tools; finish_task ends it after this round.
                    boolean finished = toolCalls.stream().anyMatch(call -> FinishTaskTool.isFinish(call.toolName()));
                    List<ToolCall> work = withoutFinish(toolCalls);
                    return runToolCalls(work, account, Map.of(), currentIteration, accumulatedToolResults).thenCompose(newResults -> finished
                            ? finalizeWorkflow(platform, modelId, account, originalPrompt, newResults.isEmpty() ? NO_TOOLS_USED : newResults, preSummaryInterceptor, newPromptTokens, newCompletionTokens, newTotalTokens)
                            : executeWorkflowLoop(platform, modelId, account, originalPrompt, newResults, currentIteration + 1, preSummaryInterceptor, newPromptTokens, newCompletionTokens, newTotalTokens));
                });
            });
        });
    }

    /**
     * Recursively handles the multi-step workflow using only an explicit, caller-provided set of tools.
     * This mirrors {@link #executeWorkflowLoop} but skips the category selection step entirely,
     * exposing the AI to exactly the tools supplied by the caller.
     */
    private CompletableFuture<AIResponse> executeWorkflowLoopWithTools(
            AIPlatform platform, String modelId, AIAccount account, String originalPrompt,
            List<AITool> providedTools, String accumulatedToolResults, int currentIteration,
            BiFunction<AIAccount, String, String> preSummaryInterceptor,
            int accumulatedPromptTokens, int accumulatedCompletionTokens, int accumulatedTotalTokens) {

        // Force termination if the iteration limit is reached to prevent infinite loops
        if (currentIteration >= this.maxIterations) {
            return finalizeWorkflow(platform, modelId, account, originalPrompt, accumulatedToolResults, preSummaryInterceptor, accumulatedPromptTokens, accumulatedCompletionTokens, accumulatedTotalTokens);
        }

        final String finalDecisionPrompt = decisionPrompt(originalPrompt, accumulatedToolResults);

        // Build a lookup of the provided tools so they can be executed without prior registration
        Map<String, AITool> toolLookup = new HashMap<>();
        for (AITool tool : providedTools) {
            toolLookup.put(tool.getName(), tool);
        }

        // Skip category selection: let the AI choose only from the explicitly provided tools
        return this.client.decideTools(platform, modelId, account, finalDecisionPrompt, withFinish(providedTools)).thenCompose(toolResult -> {
            List<ToolCall> toolCalls = toolResult.data();

            int newPromptTokens = accumulatedPromptTokens + toolResult.promptTokens();
            int newCompletionTokens = accumulatedCompletionTokens + toolResult.completionTokens();
            int newTotalTokens = accumulatedTotalTokens + toolResult.totalTokens();

            // Trigger condition: AI decides to stop by not calling any tools
            if (toolCalls == null || toolCalls.isEmpty()) {
                String finalResults = accumulatedToolResults.isEmpty() ? NO_TOOLS_USED : accumulatedToolResults;
                return finalizeWorkflow(platform, modelId, account, originalPrompt, finalResults, preSummaryInterceptor, newPromptTokens, newCompletionTokens, newTotalTokens);
            }

            // Wait for all tools to finish, accumulate results, and loop; finish_task ends it after this round
            boolean finished = toolCalls.stream().anyMatch(call -> FinishTaskTool.isFinish(call.toolName()));
            List<ToolCall> work = withoutFinish(toolCalls);
            return runToolCalls(work, account, toolLookup, currentIteration, accumulatedToolResults).thenCompose(newResults -> finished
                    ? finalizeWorkflow(platform, modelId, account, originalPrompt, newResults.isEmpty() ? NO_TOOLS_USED : newResults, preSummaryInterceptor, newPromptTokens, newCompletionTokens, newTotalTokens)
                    : executeWorkflowLoopWithTools(platform, modelId, account, originalPrompt, providedTools, newResults, currentIteration + 1, preSummaryInterceptor, newPromptTokens, newCompletionTokens, newTotalTokens));
        });
    }

    /**
     * Adds {@code finish_task} to the tools an agent is offered, so an agent
     * running without an iteration limit can end its own loop.
     *
     * @param tools The tools chosen for this iteration.
     * @return The same tools plus {@code finish_task}.
     */
    private List<AITool> withFinish(List<AITool> tools) {
        List<AITool> offered = new ArrayList<>(tools);
        offered.add(this.finishTask);
        return offered;
    }

    /**
     * Drops the {@code finish_task} calls, which end the loop rather than run.
     *
     * @param calls The calls the AI asked for.
     * @return Every other call.
     */
    private static List<ToolCall> withoutFinish(List<ToolCall> calls) {
        List<ToolCall> work = new ArrayList<>();
        for (ToolCall call : calls) {
            if (!FinishTaskTool.isFinish(call.toolName())) {
                work.add(call);
            }
        }
        return work;
    }

    /**
     * Runs every tool call of one iteration in parallel and appends their
     * results to what the workflow has gathered so far.
     *
     * @param toolCalls        The calls the AI asked for.
     * @param account          The account the tools run on behalf of.
     * @param toolLookup       Explicitly provided tools, keyed by name; empty for the full workflow.
     * @param currentIteration The iteration these calls belong to, used to label the results.
     * @param accumulated      The results gathered by earlier iterations.
     * @return A future completing with the accumulated results plus this iteration's.
     */
    private CompletableFuture<String> runToolCalls(List<ToolCall> toolCalls, AIAccount account, Map<String, AITool> toolLookup,
                                                   int currentIteration, String accumulated) {
        List<CompletableFuture<String>> executionFutures = new ArrayList<>();
        for (ToolCall call : toolCalls) {
            CompletableFuture<String> execution = this.tools.execute(call.toolName(), call.arguments(), account, toolLookup)
                    .thenApply(result -> "Step " + (currentIteration + 1) + " - Tool '" + call.toolName() + "' Result:\n" + result + "\n");
            executionFutures.add(execution);
        }

        return CompletableFuture.allOf(executionFutures.toArray(new CompletableFuture[0])).thenApply(v -> {
            StringBuilder newResults = new StringBuilder(accumulated);
            for (CompletableFuture<String> f : executionFutures) {
                newResults.append(f.join());
            }
            return newResults.toString();
        });
    }

    /**
     * Builds the prompt one iteration decides from: the original prompt, plus
     * what earlier tools returned and an instruction to stop once that is
     * enough.
     *
     * @param originalPrompt The prompt that started the workflow.
     * @param accumulated    The results gathered so far; empty on the first iteration.
     * @return The prompt to send to the decision calls.
     */
    private static String decisionPrompt(String originalPrompt, String accumulated) {
        if (accumulated.isEmpty()) {
            return originalPrompt;
        }
        // Provide context to the AI so it knows what has already been executed
        return originalPrompt + "\n\n--- Context from previous tool actions ---\n" + accumulated
                + "\n-----------------------------------\nBased on the results above, do you need to execute more tools to fully answer the original prompt? If the information is sufficient, call finish_task.";
    }

    /**
     * Handles the final summary generation process once the workflow loop completes.
     */
    private CompletableFuture<AIResponse> finalizeWorkflow(
            AIPlatform platform, String modelId, AIAccount account, String originalPrompt,
            String toolResults, BiFunction<AIAccount, String, String> preSummaryInterceptor,
            int promptTokens, int completionTokens, int totalTokens) {

        String finalToolResults = toolResults;
        if (preSummaryInterceptor != null) {
            finalToolResults = preSummaryInterceptor.apply(account, finalToolResults);
        }

        return this.client.generateFinalSummary(platform, modelId, account, originalPrompt, finalToolResults).thenApply(finalResponse ->
            new AIResponse(
                finalResponse.content(),
                promptTokens + finalResponse.promptTokens(),
                completionTokens + finalResponse.completionTokens(),
                totalTokens + finalResponse.totalTokens()
            )
        );
    }
}
