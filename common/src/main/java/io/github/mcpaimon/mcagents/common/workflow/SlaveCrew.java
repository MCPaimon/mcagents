package io.github.mcpaimon.mcagents.common.workflow;

import io.github.mcengine.mclibs.api.agent.FollowUps;
import io.github.mcengine.mclibs.api.agent.Modality;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.common.Workers;
import io.github.mcpaimon.mcagents.common.client.TokenUsage;
import io.github.mcpaimon.mcagents.tools.agent.AGENT_TYPE;
import io.github.mcpaimon.mcagents.tools.agent.ReportToMasterTool;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The slaves of one session: starts them, never more at the same time than allowed, keeps
 * their scopes apart, and collects what they report for the master.
 *
 * <p>An id and a scope belong to one slave for the whole session. Every function may be called
 * on any thread.</p>
 */
final class SlaveCrew {

    /** How many work at once when the player set no limit, so one prompt cannot open calls without end. */
    static final int MOST_AT_ONCE = 50;
    private static final int TASK_PREVIEW = 80;

    private final AgentWorkflow workflow;
    private final ProviderSettings settings;
    private final AgentTask session;
    private final int mostAtOnce;
    private final Consumer<String> progress;
    private final Consumer<TokenUsage> spend;
    private final Runnable onNews;

    private final Map<String, Slave> slaves = new LinkedHashMap<>();
    private final List<Slave> assigned = new ArrayList<>();
    private final StringBuilder news = new StringBuilder();
    private boolean foundSomething;
    private boolean refusedForRoom;

    /**
     * @param workflow   Runs each slave.
     * @param settings   The models and the time limit of a slave.
     * @param session    What the session answers.
     * @param mostAtOnce How many slaves may work at the same time.
     * @param progress   Receives the reports meant for the caller.
     * @param spend      Receives the tokens of each slave.
     * @param onNews     Runs when a slave is done or found something.
     */
    SlaveCrew(AgentWorkflow workflow, ProviderSettings settings, AgentTask session, int mostAtOnce,
              Consumer<String> progress, Consumer<TokenUsage> spend, Runnable onNews) {
        this.workflow = workflow;
        this.settings = settings;
        this.session = session;
        this.mostAtOnce = Math.min(mostAtOnce, MOST_AT_ONCE);
        this.progress = progress;
        this.spend = spend;
        this.onNews = onNews;
    }

    /** Assigns a new slave. It starts with {@link #launch}. Returns why it cannot, blank when it can. */
    synchronized String spawn(String id, AGENT_TYPE type, Modality modality, String scope, String task) {
        if (this.slaves.containsKey(id)) {
            return "Error: agent-id '" + id + "' is already used in this session. Use a new agent-id, or continue_slave.";
        }
        String problem = scopeProblem(id, scope);
        if (problem.isEmpty()) {
            problem = roomProblem();
        }
        if (problem.isEmpty()) {
            Slave slave = new Slave(id, type, modality, scope, task);
            this.slaves.put(id, slave);
            this.assigned.add(slave);
        }
        return problem;
    }

    /** Gives a slave a new scope and more to do. Returns why it cannot, blank when it can. */
    synchronized String goOn(String id, String scope, String task) {
        Slave slave = this.slaves.get(id);
        if (slave == null) {
            return "Error: there is no slave '" + id + "'. Spawn one with spawn_slave.";
        }
        String problem = scopeProblem(id, scope);
        if (!problem.isEmpty()) {
            return problem;
        }
        if (slave.working) {
            if (!slave.followUps.offer("Your master changed your scope to: " + scope + "\nDo this as well: " + task)) {
                return "Error: slave '" + id + "' is just finishing. Continue it when its report is here.";
            }
            slave.scope = scope;
            return "";
        }
        problem = roomProblem();
        if (problem.isEmpty()) {
            slave.scope = scope;
            slave.task = task;
            slave.followUps = new FollowUps();
            slave.working = true;
            this.assigned.add(slave);
        }
        return problem;
    }

    private String scopeProblem(String id, String scope) {
        return this.slaves.values().stream().filter(other -> !other.id.equals(id) && other.hasScope(scope)).findFirst()
                .map(other -> "Error: slave '" + other.id + "' already has this scope. Give every slave a scope of its own.").orElse("");
    }

    private String roomProblem() {
        if (working() < this.mostAtOnce) {
            return "";
        }
        this.refusedForRoom = true;
        return "Error: at most " + this.mostAtOnce + " slaves work at the same time. Assign the rest when one is done.";
    }

    /** Starts every slave that was assigned since the last call. Each one knows the scopes of the others. */
    void launch() {
        Map<Slave, String> prompts = new LinkedHashMap<>();
        synchronized (this) {
            for (Slave slave : this.assigned) {
                prompts.put(slave, slave.prompt(this.slaves.values().stream()
                        .filter(other -> other != slave && other.working).map(other -> other.scope).toList()));
            }
            this.assigned.clear();
        }
        prompts.forEach(this::run);
    }

    private void run(Slave slave, String prompt) {
        this.progress.accept("Assigned " + slave.id + " (" + slave.type.key() + ", " + slave.modality.key() + "): " + preview(slave.task));

        // Whichever settles first wins: the slave's answer, its failure, or the timeout. A timeout
        // also stops the slave: it finishes no other call and its late answer is dropped, but its tokens count.
        AtomicBoolean settled = new AtomicBoolean();
        this.workflow.run(task(slave, prompt, settled)).whenComplete((reply, error) -> {
            if (error == null) {
                this.spend.accept(reply.usage());
            }
            if (!settled.compareAndSet(false, true)) {
                return;
            }
            String reason = error == null ? "" : ErrorText.of(error);
            this.progress.accept(error == null ? slave.id + " finished its task." : slave.id + " failed: " + reason);
            finish(slave, error == null ? reply.data() : "Slave failed: " + reason);
        });
        int seconds = this.settings.slaveTimeoutSeconds();
        if (seconds > 0) {
            CompletableFuture.delayedExecutor(seconds, TimeUnit.SECONDS, Workers.POOL).execute(() -> {
                if (settled.compareAndSet(false, true)) {
                    this.progress.accept(slave.id + " timed out after " + seconds + "s.");
                    finish(slave, "Timeout: slave '" + slave.id + "' did not finish its task within " + seconds
                            + "s, so it has no answer.");
                }
            });
        }
    }

    /** A text slave runs on the caller's model, any other on the model set for its modality. */
    private AgentTask task(Slave slave, String prompt, AtomicBoolean settled) {
        String model = slave.modality == Modality.TEXT ? "" : this.settings.model(slave.modality);
        return new AgentTask(model.isBlank() ? this.session.access() : this.session.access().withModel(model),
                this.session.caller(), this.session.mode(), prompt, this.session.tools(),
                List.of(new ReportToMasterTool(finding -> found(slave, finding, settled))), this.session.maxIterations(),
                slave.followUps, () -> settled.get() || this.session.isStopped());
    }

    private void found(Slave slave, String finding, AtomicBoolean settled) {
        if (settled.get()) {
            return;
        }
        synchronized (this) {
            this.news.append("--- Outside its scope, slave '").append(slave.id).append("' found ---\n").append(finding).append('\n');
            this.foundSomething = true;
        }
        this.progress.accept(slave.id + " reported something outside its scope: " + preview(finding));
        this.onNews.run();
    }

    private void finish(Slave slave, String report) {
        synchronized (this) {
            slave.working = false;
            slave.report = report;
            this.news.append("--- Report from slave '").append(slave.id).append("' (").append(slave.type.key()).append(", ")
                    .append(slave.modality.key()).append(") ---\n").append(report).append('\n');
        }
        this.onNews.run();
    }

    /** Takes what was reported since the last call. */
    synchronized String takeNews() {
        String taken = this.news.toString();
        this.news.setLength(0);
        this.foundSomething = false;
        this.refusedForRoom = false;
        return taken;
    }

    /** {@return whether the master has something to decide: all are done, one found something, or there is room it waited for} */
    synchronized boolean needsMaster() {
        return working() == 0 || this.foundSomething || this.refusedForRoom && working() < this.mostAtOnce;
    }

    /** {@return whether a slave found something outside its scope that the master has not read} */
    synchronized boolean foundSomething() {
        return this.foundSomething;
    }

    /** {@return whether no slave works} */
    synchronized boolean isIdle() {
        return working() == 0;
    }

    /** {@return whether no slave was ever assigned} */
    synchronized boolean isEmpty() {
        return this.slaves.isEmpty();
    }

    private long working() {
        return this.slaves.values().stream().filter(slave -> slave.working).count();
    }

    /** {@return how many may work at the same time} */
    int mostAtOnce() {
        return this.mostAtOnce;
    }

    /** {@return one line for each slave, for the master} */
    synchronized String overview() {
        return this.slaves.values().stream().map(slave -> "- " + slave.id + " (" + slave.type.key() + ", "
                + (slave.working ? "still working" : "done") + "): " + slave.scope).collect(Collectors.joining("\n"));
    }

    private static String preview(String text) {
        String oneLine = text.replaceAll("\\s+", " ").trim();
        return oneLine.length() <= TASK_PREVIEW ? oneLine : oneLine.substring(0, TASK_PREVIEW - 3) + "...";
    }
}
