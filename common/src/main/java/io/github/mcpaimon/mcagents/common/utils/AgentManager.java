package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.AIResponse;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.IAIWorkflowClient;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.ToolCall;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.tools.agent.AGENT_TYPE;
import io.github.mcpaimon.mcagents.tools.agent.FinishTaskTool;
import io.github.mcpaimon.mcagents.tools.agent.MODALITY;
import io.github.mcpaimon.mcagents.tools.agent.SpawnAgentTool;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/**
 * The manager of one session: the agent that receives a prompt, hands every
 * piece of the work to agents it spawns, and writes the answer from what they
 * report.
 *
 * <p>The manager never works by itself, even when the prompt is a single
 * step. It is offered only {@code spawn_agent} and {@code finish_task}, so the
 * only thing it can do is assign work; each agent runs the staged tool
 * workflow on its own task and answers the manager alone. The manager keeps
 * the caller posted through a progress listener as agents are assigned and
 * report back, and stops when it calls {@code finish_task}, when it calls
 * nothing more, or when the iteration limit is reached.</p>
 *
 * <p>One instance serves one session and is then discarded, so no two
 * players or operations ever share a manager, and an agent id is unique only
 * within the session that used it.</p>
 */
final class AgentManager {

    /**
     * The text the answer is written from when no agent reported anything.
     */
    private static final String NO_REPORTS = "No agents reported anything.";

    /**
     * The longest task text a progress report repeats before shortening it.
     */
    private static final int TASK_PREVIEW = 80;

    /**
     * The engine each agent's workflow runs on.
     */
    private final AIWorkflowEngine engine;

    /**
     * The client the manager's own calls are issued through.
     */
    private final IAIWorkflowClient client;

    /**
     * The platform every call goes to.
     */
    private final AIPlatform platform;

    /**
     * The caller's model, which the manager and every text agent run on.
     */
    private final String modelId;

    /**
     * The account whose token authorizes every call of the session.
     */
    private final AIAccount account;

    /**
     * The prompt the session answers.
     */
    private final String prompt;

    /**
     * The tools an agent is limited to, or null for the full category funnel.
     */
    private final List<AITool> providedTools;

    /**
     * Modifies an agent's tool results before it summarizes them; may be null.
     */
    private final BiFunction<AIAccount, String, String> interceptor;

    /**
     * Receives the progress reports meant for the caller; never null.
     */
    private final Consumer<String> progress;

    /**
     * The most rounds of assignments the manager makes.
     */
    private final int maxIterations;

    /**
     * The model of each non-text modality.
     */
    private final Map<MODALITY, String> modalityModels;

    /**
     * Seconds an agent may work before its answer is replaced by a timeout
     * report; zero or less waits for ever.
     */
    private final int workerTimeoutSeconds;

    /**
     * Every agent id used in this session.
     */
    private final Set<String> usedIds = ConcurrentHashMap.newKeySet();

    /**
     * The tools the manager is offered: {@code spawn_agent} and {@code finish_task}.
     */
    private final List<AITool> controlTools;

    /** Prompt tokens the whole session spent. */
    private final AtomicInteger promptTokens = new AtomicInteger();
    /** Completion tokens the whole session spent. */
    private final AtomicInteger completionTokens = new AtomicInteger();
    /** Total tokens the whole session spent. */
    private final AtomicInteger totalTokens = new AtomicInteger();

    /**
     * Builds the manager of one session.
     *
     * @param engine         The engine each agent's workflow runs on.
     * @param client         The client the manager's own calls are issued through.
     * @param platform       The platform every call goes to.
     * @param modelId        The caller's model.
     * @param account        The account whose token authorizes the calls.
     * @param prompt         The prompt the session answers.
     * @param providedTools  The tools agents are limited to, or null for the full funnel.
     * @param interceptor    Modifies an agent's tool results before its summary; may be null.
     * @param progress       Receives progress reports; may be null.
     * @param maxIterations  The most rounds of assignments the manager makes.
     * @param modalityModels The model of each non-text modality.
     * @param workerTimeoutSeconds Seconds an agent may work; zero or less waits for ever.
     */
    AgentManager(AIWorkflowEngine engine, IAIWorkflowClient client, AIPlatform platform, String modelId,
                 AIAccount account, String prompt, List<AITool> providedTools,
                 BiFunction<AIAccount, String, String> interceptor, Consumer<String> progress,
                 int maxIterations, Map<MODALITY, String> modalityModels, int workerTimeoutSeconds) {
        this.engine = engine;
        this.client = client;
        this.platform = platform;
        this.modelId = modelId;
        this.account = account;
        this.prompt = prompt;
        this.providedTools = providedTools;
        this.interceptor = interceptor;
        this.progress = safe(progress);
        this.maxIterations = maxIterations;
        this.modalityModels = Map.copyOf(modalityModels);
        this.workerTimeoutSeconds = workerTimeoutSeconds;
        this.controlTools = List.of(new SpawnAgentTool(this::spawn), new FinishTaskTool());
    }

    /**
     * Runs the session to its answer.
     *
     * @return A future completing with the answer and the tokens the whole session spent.
     */
    CompletableFuture<AIResponse> run() {
        return round(0, "");
    }

    /**
     * Lets the manager make one round of assignments, then either finishes or
     * goes round again with what the agents reported.
     *
     * @param iteration The round about to be made, from zero.
     * @param reports   Everything the agents reported in earlier rounds.
     * @return A future completing with the session's answer.
     */
    private CompletableFuture<AIResponse> round(int iteration, String reports) {
        if (iteration >= this.maxIterations) {
            return answer(reports);
        }

        return this.client.decideTools(this.platform, this.modelId, this.account, managerPrompt(reports), this.controlTools)
                .thenCompose(decision -> {
                    count(decision.promptTokens(), decision.completionTokens(), decision.totalTokens());

                    List<ToolCall> calls = (decision.data() == null) ? List.of() : decision.data();
                    List<ToolCall> spawns = new ArrayList<>();
                    boolean finished = false;
                    for (ToolCall call : calls) {
                        if (SpawnAgentTool.NAME.equals(call.toolName())) {
                            spawns.add(call);
                        } else if (FinishTaskTool.isFinish(call.toolName())) {
                            finished = true;
                        }
                    }

                    if (spawns.isEmpty()) {
                        if (reports.isEmpty()) {
                            // The manager never answers by itself: with nothing
                            // assigned yet, the whole prompt goes to one executor.
                            spawns.add(defaultAssignment());
                        } else {
                            return answer(reports);
                        }
                    }

                    boolean done = finished;
                    return assign(spawns).thenCompose(newReports -> {
                        String all = reports + newReports;
                        return done ? answer(all) : round(iteration + 1, all);
                    });
                });
    }

    /**
     * Runs every assignment of one round in parallel and gathers the reports.
     *
     * @param spawns The {@code spawn_agent} calls the manager made.
     * @return A future completing with the round's reports, one block per agent.
     */
    private CompletableFuture<String> assign(List<ToolCall> spawns) {
        AITool spawnTool = this.controlTools.get(0);
        List<CompletableFuture<String>> reports = new ArrayList<>();
        for (ToolCall call : spawns) {
            Map<String, Object> arguments = (call.arguments() == null) ? Map.of() : call.arguments();
            String label = "--- Report from agent '" + arguments.getOrDefault(SpawnAgentTool.AGENT_ID, "?") + "' ("
                    + arguments.getOrDefault(SpawnAgentTool.TYPE, "?") + ", "
                    + arguments.getOrDefault(SpawnAgentTool.MODALITY_ARG, "?") + ") ---\n";
            reports.add(spawnTool.execute(arguments, this.account)
                    .exceptionally(e -> "Error: " + rootMessage(e))
                    .thenApply(result -> label + result + "\n"));
        }

        return CompletableFuture.allOf(reports.toArray(new CompletableFuture[0])).thenApply(v -> {
            StringBuilder joined = new StringBuilder();
            for (CompletableFuture<String> report : reports) {
                joined.append(report.join());
            }
            return joined.toString();
        });
    }

    /**
     * Runs one agent the manager asked for, on its own task and modality.
     *
     * @param agentId  The id the manager gave it.
     * @param type     The kind of agent.
     * @param modality The modality it runs on; always available.
     * @param task     Its task.
     * @return A future completing with what the agent answered.
     */
    private CompletableFuture<String> spawn(String agentId, AGENT_TYPE type, MODALITY modality, String task) {
        if (!this.usedIds.add(agentId)) {
            return CompletableFuture.completedFuture("Error: agent-id '" + agentId
                    + "' is already used in this session. Spawn the agent again with a new agent-id.");
        }

        this.progress.accept("Assigned " + agentId + " (" + type.key() + ", " + modality.key() + "): " + preview(task));

        String model = (modality == MODALITY.TEXT) ? this.modelId : this.modalityModels.getOrDefault(modality, this.modelId);

        // Whichever settles first wins: the agent's answer, its failure, or
        // the timeout. A late answer after a timeout is dropped, so the
        // manager never hears from that agent twice. The winner reports
        // progress and counts tokens before completing, because completing
        // can run the manager's final answer on this same thread.
        CompletableFuture<String> report = new CompletableFuture<>();
        AtomicBoolean settled = new AtomicBoolean();
        this.engine.runAgent(this.platform, model, this.account, agentPrompt(type, task), this.providedTools, this.interceptor)
                .whenComplete((response, error) -> {
                    if (!settled.compareAndSet(false, true)) {
                        return;
                    }
                    if (error == null) {
                        count(response.promptTokens(), response.completionTokens(), response.totalTokens());
                        this.progress.accept(agentId + " finished its task.");
                        report.complete(response.content());
                    } else {
                        String reason = rootMessage(error);
                        this.progress.accept(agentId + " failed: " + reason);
                        report.complete("Agent failed: " + reason);
                    }
                });

        if (this.workerTimeoutSeconds > 0) {
            CompletableFuture.delayedExecutor(this.workerTimeoutSeconds, TimeUnit.SECONDS).execute(() -> {
                if (settled.compareAndSet(false, true)) {
                    this.progress.accept(agentId + " timed out after " + this.workerTimeoutSeconds + "s.");
                    report.complete(timeoutReport(agentId, this.workerTimeoutSeconds));
                }
            });
        }
        return report;
    }

    /**
     * Builds the report the manager receives from an agent that ran out of time.
     *
     * @param agentId The agent.
     * @param seconds How long it was given.
     * @return The timeout report.
     */
    static String timeoutReport(String agentId, int seconds) {
        return "Timeout: worker '" + agentId + "' did not finish its task within " + seconds + "s, so it has no answer.";
    }

    /**
     * Writes the session's answer from the agents' reports, as the manager.
     *
     * @param reports Everything the agents reported.
     * @return A future completing with the answer and the session's whole token cost.
     */
    private CompletableFuture<AIResponse> answer(String reports) {
        String results = reports.isEmpty() ? NO_REPORTS : "Reports from the agents the manager assigned:\n" + reports;
        return this.client.generateFinalSummary(this.platform, this.modelId, this.account, this.prompt, results)
                .thenApply(summary -> {
                    count(summary.promptTokens(), summary.completionTokens(), summary.totalTokens());
                    return new AIResponse(summary.content(), this.promptTokens.get(), this.completionTokens.get(), this.totalTokens.get());
                });
    }

    /**
     * Builds the assignment made when the manager assigned nothing in its first
     * round: one executor, on the whole prompt, in text.
     *
     * @return The {@code spawn_agent} call.
     */
    private ToolCall defaultAssignment() {
        String id = AGENT_TYPE.EXECUTOR.key() + "-1";
        for (int n = 2; this.usedIds.contains(id); n++) {
            id = AGENT_TYPE.EXECUTOR.key() + "-" + n;
        }
        return new ToolCall(SpawnAgentTool.NAME, Map.of(
                SpawnAgentTool.AGENT_ID, id,
                SpawnAgentTool.TYPE, AGENT_TYPE.EXECUTOR.key(),
                SpawnAgentTool.MODALITY_ARG, MODALITY.TEXT.key(),
                SpawnAgentTool.TASK, this.prompt));
    }

    /**
     * Builds the prompt the manager decides each round from.
     *
     * @param reports Everything the agents reported so far; empty in the first round.
     * @return The prompt.
     */
    private String managerPrompt(String reports) {
        StringBuilder text = new StringBuilder()
                .append("You are the manager agent. You never do the work yourself, even when the request is a single step: ")
                .append("hand every piece of work to an agent with spawn_agent, giving each a new agent-id, a type, ")
                .append("a modality (text, decisions, embeddings or rerank) and a complete task. ")
                .append("Spawn several agents in one turn when the work splits into independent parts. ")
                .append("When the agents' reports fully answer the request, call finish_task.\n\n")
                .append("Request:\n").append(this.prompt);
        if (!reports.isEmpty()) {
            text.append("\n\n--- Reports from your agents so far ---\n").append(reports)
                    .append("---\nAgent ids already used: ").append(String.join(", ", this.usedIds))
                    .append("\nA report starting with 'Timeout:' means that worker ran out of time and has no answer; ")
                    .append("spawn a new agent to retry it, or answer with what you have.")
                    .append("\nSpawn more agents if anything is still missing; otherwise call finish_task.");
        }
        return text.toString();
    }

    /**
     * Builds the prompt an agent works its task from.
     *
     * @param type The kind of agent.
     * @param task The task the manager gave it.
     * @return The prompt.
     */
    private static String agentPrompt(AGENT_TYPE type, String task) {
        return "You are a " + type.key() + " agent: " + type.description()
                + " Your manager assigned you the task below. Complete it, using tools when they help, "
                + "and answer only with the result for your manager.\n\nTask:\n" + task;
    }

    /**
     * Adds one call's token cost to the session's.
     */
    private void count(int prompt, int completion, int total) {
        this.promptTokens.addAndGet(prompt);
        this.completionTokens.addAndGet(completion);
        this.totalTokens.addAndGet(total);
    }

    /**
     * Shortens a task for a progress report.
     *
     * @param task The task.
     * @return The task, cut to {@value #TASK_PREVIEW} characters.
     */
    private static String preview(String task) {
        String oneLine = task.replaceAll("\\s+", " ").trim();
        return oneLine.length() <= TASK_PREVIEW ? oneLine : oneLine.substring(0, TASK_PREVIEW - 3) + "...";
    }

    /**
     * Wraps a progress listener so a failing listener can never break the session.
     *
     * @param listener The caller's listener; may be null.
     * @return A listener that is never null and never throws.
     */
    private static Consumer<String> safe(Consumer<String> listener) {
        if (listener == null) {
            return message -> { };
        }
        return message -> {
            try {
                listener.accept(message);
            } catch (RuntimeException ignored) {
                // A report the caller could not show is not a reason to stop working.
            }
        };
    }

    /**
     * Finds the message of the innermost cause of a failure.
     *
     * @param error The failure.
     * @return Its root message, or its type when it has none.
     */
    static String rootMessage(Throwable error) {
        Throwable root = error;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return (root.getMessage() == null) ? root.getClass().getSimpleName() : root.getMessage();
    }
}
