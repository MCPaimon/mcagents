package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.AIResponse;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.AIWorkflowResult;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.IAIWorkflowClient;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.ToolCall;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.tools.agent.FinishTaskTool;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * One agent's loop: the staged funnel an agent runs on its task until it
 * stops asking for tools.
 *
 * <p>Each iteration the AI picks categories, the tools in them are narrowed by
 * name and description, and the finalists are sent with their full schemas so
 * it can produce concrete calls. The calls run in parallel, their results feed
 * the next iteration, and once the AI calls nothing more, calls
 * {@code finish_task}, or reaches the iteration limit, a summary is written
 * from everything gathered. A caller that supplies its own tools skips the
 * first two stages and offers exactly those.</p>
 *
 * <p>{@link AIWorkflowEngine} owns the configuration and hands each agent's
 * run here; {@link AgentManager} decides what the agents work on.</p>
 */
final class AgentWorkflow {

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
     * The maximum number of iterations of an agent's loop,
     * {@link Integer#MAX_VALUE} when it runs until it finishes.
     */
    private final int maxIterations;

    /**
     * The tool an agent calls to end its own loop.
     */
    private final AITool finishTask = new FinishTaskTool();

    /**
     * Builds the loop.
     *
     * @param client        The client every AI call is issued through.
     * @param tools         The registry the funnel selects and runs tools from.
     * @param categories    The registry the funnel selects categories from.
     * @param maxIterations The maximum number of iterations per loop.
     */
    AgentWorkflow(IAIWorkflowClient client, ToolRegistry tools, CategoryRegistry categories, int maxIterations) {
        this.client = client;
        this.tools = tools;
        this.categories = categories;
        this.maxIterations = maxIterations;
    }

    /**
     * Runs one agent's loop on its task.
     *
     * @param platform      The platform to call.
     * @param modelId       The model the agent runs on.
     * @param account       The account whose token authorizes the calls.
     * @param prompt        The agent's prompt, carrying its task.
     * @param providedTools The tools the agent is limited to, or null for the full funnel.
     * @param interceptor   A function to modify tool results before the summary; may be null.
     * @return A future completing with the agent's answer and the tokens it spent.
     */
    CompletableFuture<AIResponse> run(AIPlatform platform, String modelId, AIAccount account, String prompt,
                                      List<AITool> providedTools, BiFunction<AIAccount, String, String> interceptor) {
        Run run = new Run(platform, modelId, account, prompt, interceptor);
        if (providedTools == null) {
            return fullLoop(run, "", 0, Tally.ZERO);
        }
        // A restricted run still only offers what this account may use.
        List<AITool> usable = this.tools.usable(providedTools, account);
        return providedLoop(run, usable, lookup(usable), "", 0, Tally.ZERO);
    }

    /**
     * What stays the same across the iterations of one agent's loop.
     *
     * @param platform    The platform to call.
     * @param modelId     The model the agent runs on.
     * @param account     The account whose token authorizes the calls.
     * @param prompt      The prompt that started the loop.
     * @param interceptor A function to modify tool results before the summary; may be null.
     */
    private record Run(AIPlatform platform, String modelId, AIAccount account, String prompt,
                       BiFunction<AIAccount, String, String> interceptor) {
    }

    /**
     * The tokens a loop has spent so far.
     *
     * @param prompt     Prompt tokens.
     * @param completion Completion tokens.
     * @param total      Total tokens.
     */
    private record Tally(int prompt, int completion, int total) {

        /** Nothing spent yet. */
        static final Tally ZERO = new Tally(0, 0, 0);

        /**
         * Adds what one decision call spent.
         *
         * @param result The call's result.
         * @return The new tally.
         */
        Tally plus(AIWorkflowResult<?> result) {
            return new Tally(prompt + result.promptTokens(), completion + result.completionTokens(),
                    total + result.totalTokens());
        }
    }

    /**
     * Recursively handles the multi-step workflow allowing the AI to autonomously decide when to stop calling tools.
     */
    private CompletableFuture<AIResponse> fullLoop(Run run, String accumulated, int iteration, Tally spent) {
        // Force termination if the iteration limit is reached to prevent infinite loops
        if (iteration >= this.maxIterations) {
            return summarize(run, accumulated, spent);
        }

        final String decisionPrompt = decisionPrompt(run.prompt(), accumulated);

        // Only the tools this account may use are ever offered, so no tokens go on the rest.
        List<AITool> usableTools = this.tools.available(run.account());
        Map<String, String> usableCategories = categoriesOf(usableTools);
        if (usableCategories.isEmpty()) {
            return summarize(run, orNoTools(accumulated), spent);
        }

        // Step 1: AI selects, in a single call, every category relevant to the prompt.
        return this.client.decideCategories(run.platform(), run.modelId(), run.account(), decisionPrompt, usableCategories).thenCompose(categoryResult -> {
            List<AITool> categoryTools = new ArrayList<>();
            List<String> selectedCategories = categoryResult.data();

            if (selectedCategories != null && !selectedCategories.isEmpty()) {
                for (AITool tool : usableTools) {
                    boolean hasMatchingCategory = tool.getCategories().stream().anyMatch(selectedCategories::contains);
                    if (hasMatchingCategory) {
                        categoryTools.add(tool);
                    }
                }
            }

            Tally afterCategories = spent.plus(categoryResult);

            // No category matched any tool: nothing to run, so answer directly.
            if (categoryTools.isEmpty()) {
                return summarize(run, orNoTools(accumulated), afterCategories);
            }

            // Step 2: Narrow the candidate tools using only their names and descriptions (no JSON
            // schema), so the expensive full tool bodies are only sent for the finalists.
            return this.client.selectTools(run.platform(), run.modelId(), run.account(), decisionPrompt, categoryTools).thenCompose(nameResult -> {
                List<String> selectedNames = nameResult.data();
                List<AITool> selectedTools = new ArrayList<>();
                if (selectedNames != null && !selectedNames.isEmpty()) {
                    for (AITool tool : categoryTools) {
                        if (selectedNames.contains(tool.getName())) {
                            selectedTools.add(tool);
                        }
                    }
                }

                Tally afterSelect = afterCategories.plus(nameResult);

                // The narrowing found nothing relevant: answer directly instead of sending full bodies.
                if (selectedTools.isEmpty()) {
                    return summarize(run, orNoTools(accumulated), afterSelect);
                }

                // Step 3 (final selection): send the full bodies (name, description, JSON schema) of
                // only the selected tools so the AI can produce concrete tool calls with arguments.
                return decideAndRun(run, decisionPrompt, selectedTools, Map.of(), accumulated, iteration, afterSelect,
                        newResults -> fullLoop(run, newResults.results(), iteration + 1, newResults.spent()));
            });
        });
    }

    /**
     * Recursively handles the multi-step workflow using only an explicit, caller-provided set of tools.
     * This mirrors {@link #fullLoop} but skips the category selection step entirely,
     * exposing the AI to exactly the tools supplied by the caller.
     */
    private CompletableFuture<AIResponse> providedLoop(Run run, List<AITool> providedTools, Map<String, AITool> toolLookup,
                                                      String accumulated, int iteration, Tally spent) {
        // Force termination if the iteration limit is reached to prevent infinite loops
        if (iteration >= this.maxIterations) {
            return summarize(run, accumulated, spent);
        }

        // Skip category selection: let the AI choose only from the explicitly provided tools
        return decideAndRun(run, decisionPrompt(run.prompt(), accumulated), providedTools, toolLookup, accumulated, iteration, spent,
                newResults -> providedLoop(run, providedTools, toolLookup, newResults.results(), iteration + 1, newResults.spent()));
    }

    /**
     * What one iteration gathered: every result so far, and the tokens spent.
     *
     * @param results The accumulated tool results.
     * @param spent   The tokens spent up to and including this iteration's decision.
     */
    private record Iteration(String results, Tally spent) {
    }

    /**
     * Asks the AI for concrete calls to the offered tools, runs them, and
     * either summarizes or hands the results to the next iteration.
     *
     * @param run        The loop's fixed inputs.
     * @param prompt     The prompt this iteration decides from.
     * @param offered    The tools offered with their full schemas.
     * @param toolLookup Explicitly provided tools, keyed by name; empty for the full workflow.
     * @param accumulated The results gathered by earlier iterations.
     * @param iteration   The current iteration.
     * @param spent      The tokens spent so far.
     * @param next       Continues the loop with this iteration's results.
     * @return A future completing with the final answer.
     */
    private CompletableFuture<AIResponse> decideAndRun(Run run, String prompt, List<AITool> offered, Map<String, AITool> toolLookup,
                                                      String accumulated, int iteration, Tally spent,
                                                      Function<Iteration, CompletableFuture<AIResponse>> next) {
        return this.client.decideTools(run.platform(), run.modelId(), run.account(), prompt, withFinish(offered)).thenCompose(toolResult -> {
            List<ToolCall> toolCalls = toolResult.data();
            Tally afterDecision = spent.plus(toolResult);

            // Trigger condition: AI decides to stop by not calling any tools
            if (toolCalls == null || toolCalls.isEmpty()) {
                return summarize(run, orNoTools(accumulated), afterDecision);
            }

            // Step 4: Wait for all tools to finish, accumulate results, and loop so the AI can
            // decide whether it still needs more categories or tools; finish_task ends it after this round.
            boolean finished = toolCalls.stream().anyMatch(call -> FinishTaskTool.isFinish(call.toolName()));
            List<ToolCall> work = withoutFinish(toolCalls);
            return runToolCalls(work, run.account(), toolLookup, iteration, accumulated).thenCompose(newResults -> finished
                    ? summarize(run, orNoTools(newResults), afterDecision)
                    : next.apply(new Iteration(newResults, afterDecision)));
        });
    }

    /**
     * Keeps the registered categories that hold at least one of the tools, so
     * the category call never lists a category the account has nothing in.
     *
     * @param usableTools The tools the account may use.
     * @return The matching categories and their descriptions.
     */
    private Map<String, String> categoriesOf(List<AITool> usableTools) {
        Set<String> used = new HashSet<>();
        for (AITool tool : usableTools) {
            List<String> toolCategories = tool.getCategories();
            if (toolCategories != null) {
                used.addAll(toolCategories);
            }
        }
        Map<String, String> categories = new LinkedHashMap<>();
        for (Map.Entry<String, String> category : this.categories.all().entrySet()) {
            if (used.contains(category.getKey())) {
                categories.put(category.getKey(), category.getValue());
            }
        }
        return categories;
    }

    /**
     * Keys the provided tools by name, so they can be executed without prior
     * registration.
     *
     * @param providedTools The tools supplied by the caller.
     * @return The tools keyed by name.
     */
    private static Map<String, AITool> lookup(List<AITool> providedTools) {
        Map<String, AITool> toolLookup = new HashMap<>();
        for (AITool tool : providedTools) {
            toolLookup.put(tool.getName(), tool);
        }
        return toolLookup;
    }

    /**
     * Gives the summary something to read when no tool produced anything.
     *
     * @param results The results gathered so far.
     * @return The results, or {@value #NO_TOOLS_USED} when there are none.
     */
    private static String orNoTools(String results) {
        return results.isEmpty() ? NO_TOOLS_USED : results;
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
    private CompletableFuture<AIResponse> summarize(Run run, String toolResults, Tally spent) {
        String finalToolResults = toolResults;
        if (run.interceptor() != null) {
            finalToolResults = run.interceptor().apply(run.account(), finalToolResults);
        }

        return this.client.generateFinalSummary(run.platform(), run.modelId(), run.account(), run.prompt(), finalToolResults).thenApply(finalResponse ->
            new AIResponse(
                finalResponse.content(),
                spent.prompt() + finalResponse.promptTokens(),
                spent.completion() + finalResponse.completionTokens(),
                spent.total() + finalResponse.totalTokens()
            )
        );
    }
}
