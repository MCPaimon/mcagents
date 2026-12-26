package io.github.mcpaimon.mcagents.common.workflow;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.Modality;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.common.Workers;
import io.github.mcpaimon.mcagents.common.client.ModelClient;
import io.github.mcpaimon.mcagents.common.client.ModelReply;
import io.github.mcpaimon.mcagents.common.client.TokenUsage;
import io.github.mcpaimon.mcagents.common.client.ToolCall;
import io.github.mcpaimon.mcagents.tools.agent.AGENT_TYPE;
import io.github.mcpaimon.mcagents.tools.agent.FinishTaskTool;
import io.github.mcpaimon.mcagents.tools.agent.SpawnAgentTool;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Collectors;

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

    private static final String NO_REPORTS = "No agents reported anything.";
    private static final int TASK_PREVIEW = 80;
    /** How many agents may work at once, and in one session. */
    private static final int MAX_PER_ROUND = 5;
    private static final int MAX_AGENTS = 10;

    private final ModelClient client;
    private final AgentWorkflow workflow;
    private final ProviderSettings settings;
    private final AgentTask session;
    private final Consumer<String> progress;
    private final Set<String> usedIds = ConcurrentHashMap.newKeySet();
    private final SpawnAgentTool spawnAgent = new SpawnAgentTool(this::spawn);
    private final List<AgentTool> controlTools = List.of(this.spawnAgent, new FinishTaskTool());
    private final AtomicReference<TokenUsage> spent = new AtomicReference<>(TokenUsage.NONE);

    /**
     * Creates the manager of one session.
     *
     * @param client   The client of the manager's own calls.
     * @param workflow Runs each agent.
     * @param settings The iteration limit, the time limit of an agent and the models.
     * @param session  What the session answers.
     * @param progress Receives the reports meant for the caller.
     */
    AgentManager(ModelClient client, AgentWorkflow workflow, ProviderSettings settings, AgentTask session,
                 Consumer<String> progress) {
        this.client = client;
        this.workflow = workflow;
        this.settings = settings;
        this.session = session;
        this.progress = progress;
    }

    /** {@return a future holding the answer and the tokens of the whole session} */
    CompletableFuture<ModelReply<String>> run() {
        return round(0, "");
    }

    /** Makes one round of assignments, then answers or goes round again with the reports. */
    private CompletableFuture<ModelReply<String>> round(int iteration, String reports) {
        if (this.session.isStopped()) {
            return CompletableFuture.failedFuture(new CancellationException("The request was given up."));
        }
        if (iteration >= this.settings.maxIterations() || this.usedIds.size() >= MAX_AGENTS) {
            return answer(reports);
        }
        return this.client.decideTools(this.session.access(), managerPrompt(reports), this.controlTools)
                .thenCompose(decision -> {
                    count(decision.usage());
                    List<ToolCall> spawns = decision.data().stream()
                            .filter(call -> SpawnAgentTool.NAME.equals(call.toolName())).toList();
                    if (spawns.isEmpty()) {
                        if (!reports.isEmpty()) {
                            return answer(reports);
                        }
                        // The manager never answers by itself: with nothing
                        // assigned yet, the whole prompt goes to one executor.
                        spawns = List.of(defaultAssignment());
                    }
                    boolean finished = decision.data().stream().anyMatch(call -> FinishTaskTool.isFinish(call.toolName()));
                    return assign(spawns).thenCompose(newReports -> finished
                            ? answer(reports + newReports)
                            : round(iteration + 1, reports + newReports));
                });
    }

    /** Runs the assignments of one round in parallel and joins the reports in order. */
    private CompletableFuture<String> assign(List<ToolCall> spawns) {
        String skipped = spawns.size() <= MAX_PER_ROUND ? "" : "Error: only the first " + MAX_PER_ROUND
                + " agents of a turn run. Spawn the others in the next turn.\n";
        List<CompletableFuture<String>> reports = spawns.stream().limit(MAX_PER_ROUND).map(call -> {
            Map<String, Object> arguments = call.arguments();
            String label = "--- Report from agent '" + arguments.getOrDefault(SpawnAgentTool.AGENT_ID, "?") + "' ("
                    + arguments.getOrDefault(SpawnAgentTool.TYPE, "?") + ", "
                    + arguments.getOrDefault(SpawnAgentTool.MODALITY_ARG, "?") + ") ---\n";
            return this.spawnAgent.execute(arguments, this.session.caller()).thenApply(report -> label + report + "\n");
        }).toList();
        return CompletableFuture.allOf(reports.toArray(CompletableFuture[]::new)).thenApply(done ->
                reports.stream().map(CompletableFuture::join).collect(Collectors.joining()) + skipped);
    }

    /** Runs one agent on its own task; the report says why when there is no answer. */
    private CompletableFuture<String> spawn(String agentId, AGENT_TYPE type, Modality modality, String task) {
        if (this.usedIds.size() >= MAX_AGENTS) {
            return CompletableFuture.completedFuture("Error: a session has at most " + MAX_AGENTS + " agents.");
        }
        if (!this.usedIds.add(agentId)) {
            return CompletableFuture.completedFuture("Error: agent-id '" + agentId
                    + "' is already used in this session. Spawn the agent again with a new agent-id.");
        }
        this.progress.accept("Assigned " + agentId + " (" + type.key() + ", " + modality.key() + "): " + preview(task));

        // Whichever settles first wins: the agent's answer, its failure, or
        // the timeout. A timeout also stops the agent: it finishes no other call
        // and its late answer is dropped, but its tokens count. The winner reports
        // progress and counts tokens before completing, because completing
        // can run the manager's final answer on this same thread.
        CompletableFuture<String> report = new CompletableFuture<>();
        AtomicBoolean settled = new AtomicBoolean();
        this.workflow.run(assignment(type, modality, task, settled)).whenComplete((reply, error) -> {
            if (!settled.compareAndSet(false, true)) {
                if (error == null) {
                    count(reply.usage());
                }
                return;
            }
            if (error == null) {
                count(reply.usage());
                this.progress.accept(agentId + " finished its task.");
                report.complete(reply.data());
            } else {
                String reason = ErrorText.of(error);
                this.progress.accept(agentId + " failed: " + reason);
                report.complete("Agent failed: " + reason);
            }
        });
        int seconds = this.settings.workerTimeoutSeconds();
        if (seconds > 0) {
            CompletableFuture.delayedExecutor(seconds, TimeUnit.SECONDS, Workers.POOL).execute(() -> {
                if (settled.compareAndSet(false, true)) {
                    this.progress.accept(agentId + " timed out after " + seconds + "s.");
                    report.complete("Timeout: worker '" + agentId + "' did not finish its task within " + seconds
                            + "s, so it has no answer.");
                }
            });
        }
        return report;
    }

    /** A text agent runs on the caller's model, any other on the model set for its modality. */
    private AgentTask assignment(AGENT_TYPE type, Modality modality, String task, AtomicBoolean settled) {
        String model = modality == Modality.TEXT ? "" : this.settings.model(modality);
        return new AgentTask(model.isBlank() ? this.session.access() : this.session.access().withModel(model),
                this.session.caller(), this.session.mode(),
                "You are a " + type.key() + " agent: " + type.description()
                        + " Your manager assigned you the task below. Complete it, using tools when they help, "
                        + "and answer only with the result for your manager.\n\nTask:\n" + task,
                this.session.tools(), () -> settled.get() || this.session.isStopped());
    }

    private CompletableFuture<ModelReply<String>> answer(String reports) {
        String results = reports.isEmpty() ? NO_REPORTS : "Reports from the agents the manager assigned:\n" + reports;
        return this.client.answer(this.session.access(), this.session.prompt(), results).thenApply(answer -> {
            count(answer.usage());
            return new ModelReply<>(answer.data(), this.spent.get());
        });
    }

    /** One executor on the whole prompt, in text. No other agent exists yet, so its id is free. */
    private ToolCall defaultAssignment() {
        return new ToolCall(SpawnAgentTool.NAME, Map.of(
                SpawnAgentTool.AGENT_ID, AGENT_TYPE.EXECUTOR.key() + "-1",
                SpawnAgentTool.TYPE, AGENT_TYPE.EXECUTOR.key(),
                SpawnAgentTool.MODALITY_ARG, Modality.TEXT.key(),
                SpawnAgentTool.TASK, this.session.prompt()));
    }

    private String managerPrompt(String reports) {
        StringBuilder text = new StringBuilder()
                .append("You are the manager agent. You never do the work yourself, even when the request is a single step: ")
                .append("hand every piece of work to an agent with spawn_agent, giving each a new agent-id, a type, ")
                .append("a modality (text, decisions, embeddings or rerank) and a complete task. ")
                .append("Spawn several agents in one turn when the work splits into independent parts. ")
                .append("When the agents' reports fully answer the request, call finish_task.\n\n")
                .append("Request:\n").append(this.session.prompt());
        if (!reports.isEmpty()) {
            text.append("\n\n--- Reports from your agents so far ---\n").append(reports)
                    .append("---\nAgent ids already used: ").append(String.join(", ", this.usedIds))
                    .append("\nA report starting with 'Timeout:' means that worker ran out of time and has no answer; ")
                    .append("spawn a new agent to retry it, or answer with what you have.")
                    .append("\nSpawn more agents if anything is still missing; otherwise call finish_task.");
        }
        return text.toString();
    }

    private void count(TokenUsage usage) {
        this.spent.accumulateAndGet(usage, TokenUsage::plus);
    }

    private static String preview(String task) {
        String oneLine = task.replaceAll("\\s+", " ").trim();
        return oneLine.length() <= TASK_PREVIEW ? oneLine : oneLine.substring(0, TASK_PREVIEW - 3) + "...";
    }
}
