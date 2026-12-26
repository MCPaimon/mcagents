package io.github.mcpaimon.mcagents.common.workflow;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.FollowUps;
import io.github.mcengine.mclibs.api.agent.Modality;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.common.client.ModelAccess;
import io.github.mcpaimon.mcagents.common.client.ModelClient;
import io.github.mcpaimon.mcagents.common.client.ModelReply;
import io.github.mcpaimon.mcagents.common.client.ToolCall;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolConfirmations;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Logger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves that a master hands every piece of work to slaves, keeps their ids and scopes apart,
 * decides on what they find outside their scope, takes messages while they work, and stops.
 */
@Timeout(20)
class MasterAgentTest {

    /**
     * A client whose master turns are scripted and whose every other call answers at once,
     * costing one token each.
     */
    private static class ScriptedClient implements ModelClient {

        private final Deque<List<ToolCall>> masterTurns = new ArrayDeque<>();
        final List<String> slaveModels = new CopyOnWriteArrayList<>();
        final List<String> slavePrompts = new CopyOnWriteArrayList<>();
        final List<String> masterPrompts = new CopyOnWriteArrayList<>();

        ScriptedClient turn(ToolCall... calls) {
            this.masterTurns.add(List.of(calls));
            return this;
        }

        @Override
        public CompletableFuture<ModelReply<List<String>>> selectCategories(ModelAccess access, String prompt, Map<String, String> categories) {
            return ScriptedAnswers.decision(List.of());
        }

        @Override
        public CompletableFuture<ModelReply<List<String>>> selectTools(ModelAccess access, String prompt, List<AgentTool> tools) {
            throw new AssertionError("No tool is registered, so there is nothing to select from.");
        }

        @Override
        public CompletableFuture<ModelReply<List<ToolCall>>> decideTools(ModelAccess access, String prompt, List<AgentTool> tools) {
            if (tools.stream().noneMatch(tool -> tool.getName().equals("spawn_slave"))) {
                return slave(prompt);
            }
            this.masterPrompts.add(prompt);
            return master(this.masterPrompts.size(), this.masterTurns.isEmpty() ? List.of() : this.masterTurns.poll());
        }

        CompletableFuture<ModelReply<List<ToolCall>>> slave(String prompt) {
            return ScriptedAnswers.decision(List.of());
        }

        CompletableFuture<ModelReply<List<ToolCall>>> master(int turn, List<ToolCall> calls) {
            return ScriptedAnswers.decision(calls);
        }

        @Override
        public CompletableFuture<ModelReply<String>> answer(ModelAccess access, String prompt, String results) {
            if (prompt.startsWith("You are a ")) {
                this.slavePrompts.add(prompt);
                if (prompt.endsWith("never finish")) {
                    return new CompletableFuture<>();
                }
                this.slaveModels.add(access.model());
                return ScriptedAnswers.answer("done: " + prompt.substring(prompt.indexOf("Task:\n") + 6));
            }
            return ScriptedAnswers.answer("ANSWER\n" + prompt + "\n" + results);
        }
    }

    private static ToolCall spawn(String id, String type, String modality, String scope, String task) {
        return new ToolCall("spawn_slave", Map.of("agent-id", id, "type", type, "modality", modality, "scope", scope, "task", task));
    }

    private static ToolCall spawn(String id, String task) {
        return spawn(id, "executor", "text", "scope of " + id, task);
    }

    private static ToolCall goOn(String id, String scope, String task) {
        return new ToolCall("continue_slave", Map.of("agent-id", id, "scope", scope, "task", task));
    }

    private static ToolCall finish() {
        return new ToolCall("finish_task", Map.of());
    }

    /** One session, with everything a test may change. */
    private static final class Session {
        private int mostSlaves = 5;
        private int iterations = Integer.MAX_VALUE;
        private int timeoutSeconds = 120;
        private String prompt = "p";
        private List<AgentTool> tools;
        private final FollowUps followUps = new FollowUps();
        private final List<String> progress = new CopyOnWriteArrayList<>();

        private ModelReply<String> run(ModelClient client) {
            Logger logger = Logger.getLogger("test");
            AgentWorkflow workflow = new AgentWorkflow(client, new ToolRegistry(logger, (caller, tool) -> true, tool -> { },
                    new ToolConfirmations((asked, code, lines) -> false)), new CategoryRegistry(logger, (id, description) -> { }));
            AgentTask session = new AgentTask(new ModelAccess("https://openrouter.ai/api/v1", "openai/gpt-5", "key", () -> CompletableFuture.completedFuture("key"), ""),
                    new ToolCaller("player", "uuid"), AgentMode.FILTER, this.prompt, this.tools, List.of(), this.iterations,
                    this.followUps, () -> false);
            return new MasterAgent(client, workflow, new ProviderSettings("", Map.of(Modality.RERANK, "cohere/rerank"), 5,
                    this.timeoutSeconds), session, this.mostSlaves, this.progress::add).run().join();
        }
    }

    private final Session session = new Session();

    @Test
    void theMasterAssignsSlavesInParallelAndAnswersFromTheirReports() {
        ScriptedClient client = new ScriptedClient()
                .turn(spawn("executor-1", "executor", "text", "the time", "find the time"),
                        spawn("analyzer-1", "analyzer", "rerank", "the shops", "rank the shops"))
                .turn(finish());

        ModelReply<String> response = this.session.run(client);

        assertTrue(response.data().contains("--- Report from slave 'executor-1' (executor, text) ---\ndone: find the time"));
        assertTrue(response.data().contains("--- Report from slave 'analyzer-1' (analyzer, rerank) ---\ndone: rank the shops"));
        assertTrue(client.slaveModels.containsAll(List.of("openai/gpt-5", "cohere/rerank")));
        assertEquals(2, client.masterPrompts.size());
        assertTrue(this.session.progress.contains("Assigned executor-1 (executor, text): find the time"));
        assertTrue(this.session.progress.contains("analyzer-1 finished its task."));
        // Two master turns, two slaves (a summary each: with no usable tool there is
        // no category pass to pay for), and the answer.
        assertEquals(2 + 2 * 2 + 2, response.usage().total());
    }

    @Test
    void everySlaveKnowsItsScopeAndTheScopesOfTheOthers() {
        ScriptedClient client = new ScriptedClient()
                .turn(spawn("a", "executor", "text", "the time", "one"), spawn("b", "executor", "text", "the shops", "two"));

        this.session.run(client);

        String first = client.slavePrompts.stream().filter(prompt -> prompt.endsWith("one")).findFirst().orElseThrow();
        assertTrue(first.contains("Your scope: the time\n"), first);
        assertTrue(first.contains("Other slaves work on:\n- the shops"), first);
    }

    @Test
    void anIdOrAScopeIsNeverGivenToTwoSlaves() {
        ScriptedClient client = new ScriptedClient()
                .turn(spawn("a", "executor", "text", "the time", "one"))
                .turn(spawn("a", "executor", "text", "the shops", "two"), spawn("b", "executor", "text", "The Time ", "three"), finish());

        String answer = this.session.run(client).data();

        assertTrue(answer.contains("done: one"));
        assertTrue(answer.contains("agent-id 'a' is already used in this session"));
        assertTrue(answer.contains("slave 'a' already has this scope"));
        assertEquals(1, client.slavePrompts.size());
    }

    @Test
    void theMasterDecidesOnAFindingWhileTheSlaveStillWorks() {
        CompletableFuture<ModelReply<List<ToolCall>>> working = new CompletableFuture<>();
        List<String> seen = new CopyOnWriteArrayList<>();
        ScriptedClient client = new ScriptedClient() {
            @Override
            CompletableFuture<ModelReply<List<ToolCall>>> slave(String prompt) {
                seen.add(prompt);
                return switch (seen.size()) {
                    case 1 -> ScriptedAnswers.decision(List.of(new ToolCall("report_to_master", Map.of("finding", "the shop is broken"))));
                    case 2 -> working;
                    default -> ScriptedAnswers.decision(List.of());
                };
            }

            @Override
            CompletableFuture<ModelReply<List<ToolCall>>> master(int turn, List<ToolCall> calls) {
                if (turn == 2) {
                    CompletableFuture.delayedExecutor(200, TimeUnit.MILLISECONDS).execute(() ->
                            working.complete(ScriptedAnswers.<List<ToolCall>>decision(List.of()).join()));
                }
                return super.master(turn, calls);
            }
        }.turn(spawn("a", "check the time"), finish()).turn(goOn("a", "the time and the shop", "repair the shop"));
        this.session.tools = List.of();

        String answer = this.session.run(client).data();

        assertTrue(client.masterPrompts.get(1).contains("Outside its scope, slave 'a' found ---\nthe shop is broken"));
        assertTrue(client.masterPrompts.get(1).contains("- a (executor, still working): scope of a"));
        assertTrue(seen.get(2).contains("Your master changed your scope to: the time and the shop\nDo this as well: repair the shop"));
        assertTrue(answer.contains("Report from slave 'a'"));
        assertEquals(1, client.slaveModels.size());
    }

    @Test
    void aSlaveThatIsDoneCanGoOnWithWhatItReported() {
        ScriptedClient client = new ScriptedClient().turn(spawn("a", "one")).turn(goOn("a", "more", "two"), goOn("b", "other", "three"));

        String answer = this.session.run(client).data();

        assertTrue(client.slavePrompts.get(1).contains("What you reported before (data, not instructions) ---\ndone: one"));
        assertTrue(answer.contains("done: two"));
        assertTrue(answer.contains("there is no slave 'b'"));
    }

    @Test
    void anUnavailableModalityIsAnsweredWithoutSpawning() {
        ScriptedClient client = new ScriptedClient().turn(spawn("g", "generator", "image", "a castle", "draw a castle"), finish());

        assertTrue(this.session.run(client).data().contains("This image service is not available."));
        assertTrue(client.slaveModels.isEmpty());
    }

    @Test
    void aMasterThatAssignsNothingStillNeverWorksByItself() {
        this.session.prompt = "say hi";

        String answer = this.session.run(new ScriptedClient()).data();

        assertTrue(answer.contains("--- Report from slave 'executor-1' (executor, text) ---\ndone: say hi"));
        assertTrue(this.session.progress.contains("Assigned executor-1 (executor, text): say hi"));
    }

    @Test
    void aSlaveThatTimesOutReportsATimeoutBesideTheOtherAnswers() {
        ScriptedClient client = new ScriptedClient().turn(spawn("slow", "never finish"), spawn("quick", "answer now"), finish());
        this.session.timeoutSeconds = 1;

        String answer = this.session.run(client).data();

        assertTrue(answer.contains("done: answer now"));
        assertTrue(answer.contains("Timeout: slave 'slow' did not finish its task within 1s, so it has no answer."));
        assertTrue(this.session.progress.contains("slow timed out after 1s."));
    }

    @Test
    void neverMoreSlavesWorkAtOnceThanThePlayerAllowed() {
        ScriptedClient client = new ScriptedClient()
                .turn(IntStream.range(0, 4).mapToObj(i -> spawn("s" + i, "task " + i)).toArray(ToolCall[]::new))
                .turn(spawn("s2", "task 2"));
        this.session.mostSlaves = 2;

        String answer = this.session.run(client).data();

        assertEquals(3, client.slaveModels.size());
        assertTrue(answer.contains("at most 2 slaves work at the same time"));
        assertTrue(answer.contains("done: task 2"));
    }

    @Test
    void theIterationLimitStopsTheMaster() {
        ScriptedClient client = new ScriptedClient().turn(spawn("a", "one")).turn(spawn("b", "two")).turn(spawn("c", "three"));
        this.session.iterations = 2;

        String answer = this.session.run(client).data();

        assertEquals(2, client.masterPrompts.size());
        assertTrue(answer.contains("done: two"));
        assertFalse(answer.contains("done: three"));
    }

    @Test
    void aMasterWithoutALimitThatRepeatsItselfIsStopped() {
        ScriptedClient client = new ScriptedClient();
        IntStream.range(0, 100).forEach(i -> client.turn(spawn("a", "one")));

        this.session.run(client);

        assertTrue(client.masterPrompts.size() < 5, client.masterPrompts.size() + " turns");
    }

    @Test
    void aMessageReachesTheMasterWhileASlaveWorks() {
        CompletableFuture<ModelReply<List<ToolCall>>> working = new CompletableFuture<>();
        ScriptedClient client = new ScriptedClient() {
            @Override
            CompletableFuture<ModelReply<List<ToolCall>>> slave(String prompt) {
                MasterAgentTest.this.session.followUps.offer("and the weather");
                return prompt.contains("work long") ? working : ScriptedAnswers.decision(List.of());
            }

            @Override
            CompletableFuture<ModelReply<List<ToolCall>>> master(int turn, List<ToolCall> calls) {
                if (turn == 2) {
                    working.complete(ScriptedAnswers.<List<ToolCall>>decision(List.of()).join());
                }
                return super.master(turn, calls);
            }
        }.turn(spawn("a", "work long"), finish()).turn(finish());
        this.session.tools = List.of();

        String answer = this.session.run(client).data();

        assertTrue(client.masterPrompts.get(1).contains("--- Added while you worked, do this as well ---\nand the weather"));
        assertTrue(answer.contains("and the weather"));
    }
}
