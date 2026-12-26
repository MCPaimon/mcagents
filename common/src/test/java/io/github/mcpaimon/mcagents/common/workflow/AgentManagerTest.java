package io.github.mcpaimon.mcagents.common.workflow;

import io.github.mcengine.mclibs.api.agent.AgentTool;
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

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Logger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves that a manager hands every piece of work to agents, keeps ids unique
 * within its session, refuses unavailable modalities, reports progress, and
 * stops on {@code finish_task}.
 */
class AgentManagerTest {


    /**
     * A client whose manager turns are scripted and whose every other call
     * answers at once, costing one token each.
     */
    private static final class ScriptedClient implements ModelClient {

        private final Deque<List<ToolCall>> managerTurns = new ArrayDeque<>();
        private final List<String> agentModels = new CopyOnWriteArrayList<>();
        private int managerCalls;

        ScriptedClient turn(ToolCall... calls) {
            this.managerTurns.add(List.of(calls));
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
            boolean manager = tools.stream().anyMatch(tool -> tool.getName().equals("spawn_agent"));
            if (!manager) {
                return ScriptedAnswers.decision(List.of());
            }
            this.managerCalls++;
            List<ToolCall> calls = this.managerTurns.isEmpty() ? List.of() : this.managerTurns.poll();
            return ScriptedAnswers.decision(calls);
        }

        @Override
        public CompletableFuture<ModelReply<String>> answer(ModelAccess access, String prompt, String results) {
            if (prompt.startsWith("You are a ")) {
                if (prompt.endsWith("never finish")) {
                    return new CompletableFuture<>();
                }
                this.agentModels.add(access.model());
                String task = prompt.substring(prompt.indexOf("Task:\n") + 6);
                return ScriptedAnswers.answer("done: " + task);
            }
            return ScriptedAnswers.answer("ANSWER\n" + results);
        }
    }

    private static ToolCall spawn(String id, String type, String modality, String task) {
        return new ToolCall("spawn_agent", Map.of("agent-id", id, "type", type, "modality", modality, "task", task));
    }

    private static ToolCall finish() {
        return new ToolCall("finish_task", Map.of());
    }

    private static ProviderSettings limits(int maxIterations, int timeoutSeconds) {
        return new ProviderSettings("", "", Map.of(Modality.RERANK, "cohere/rerank"), maxIterations, timeoutSeconds);
    }

    private static ModelReply<String> run(ModelClient client, ProviderSettings settings, String model, String prompt,
                                          Consumer<String> progress) {
        Logger logger = Logger.getLogger("test");
        AgentWorkflow workflow = new AgentWorkflow(client, new ToolRegistry(logger, (caller, tool) -> true, tool -> { },
                        new ToolConfirmations((asked, code, lines) -> false)),
                new CategoryRegistry(logger, (id, description) -> { }), settings.maxIterations());
        AgentTask session = new AgentTask(new ModelAccess("https://openrouter.ai/api/v1", model, "key"),
                new ToolCaller("player", "uuid"), AgentMode.FILTER, prompt, null, () -> false);
        return new AgentManager(client, workflow, settings, session, progress).run().join();
    }

    private static ModelReply<String> run(ModelClient client, int maxIterations) {
        return run(client, limits(maxIterations, 120), "m", "p", report -> { });
    }

    @Test
    void managerAssignsAgentsInParallelAndAnswersFromTheirReports() {
        ScriptedClient client = new ScriptedClient()
                .turn(spawn("executor-1", "executor", "text", "find the time"),
                        spawn("analyzer-1", "analyzer", "rerank", "rank the shops"))
                .turn(finish());
        List<String> progress = new CopyOnWriteArrayList<>();

        ModelReply<String> response = run(client, limits(Integer.MAX_VALUE, 120), "openai/gpt-5", "What time is it and which shop is best?", progress::add);

        assertTrue(response.data().startsWith("ANSWER"));
        assertTrue(response.data().contains("--- Report from agent 'executor-1' (executor, text) ---\ndone: find the time"));
        assertTrue(response.data().contains("--- Report from agent 'analyzer-1' (analyzer, rerank) ---\ndone: rank the shops"));
        assertTrue(client.agentModels.containsAll(List.of("openai/gpt-5", "cohere/rerank")));
        assertEquals(2, client.managerCalls);
        assertTrue(progress.contains("Assigned executor-1 (executor, text): find the time"));
        assertTrue(progress.contains("analyzer-1 finished its task."));
        // Two manager turns, two agents (a summary each: with no usable tool there is
        // no category pass to pay for), and the answer.
        assertEquals(2 + 2 * 2 + 2, response.usage().total());
    }

    @Test
    void anAgentIdIsNeverReusedWithinASession() {
        ScriptedClient client = new ScriptedClient()
                .turn(spawn("a", "executor", "text", "one"))
                .turn(spawn("a", "executor", "text", "two"), finish());

        ModelReply<String> response = run(client, Integer.MAX_VALUE);

        assertTrue(response.data().contains("done: one"));
        assertTrue(response.data().contains("agent-id 'a' is already used in this session"));
    }

    @Test
    void anUnavailableModalityIsAnsweredWithoutSpawning() {
        ScriptedClient client = new ScriptedClient()
                .turn(spawn("g", "generator", "image", "draw a castle"), finish());

        ModelReply<String> response = run(client, Integer.MAX_VALUE);

        assertTrue(response.data().contains("This image service is not available."));
        assertTrue(client.agentModels.isEmpty());
    }

    @Test
    void aManagerThatAssignsNothingStillNeverWorksByItself() {
        ScriptedClient client = new ScriptedClient();
        List<String> progress = new CopyOnWriteArrayList<>();

        ModelReply<String> response = run(client, limits(Integer.MAX_VALUE, 120), "m", "say hi", progress::add);

        assertTrue(response.data().contains("--- Report from agent 'executor-1' (executor, text) ---\ndone: say hi"));
        assertTrue(progress.contains("Assigned executor-1 (executor, text): say hi"));
    }

    @Test
    void aWorkerThatTimesOutReportsATimeoutBesideTheOtherAnswers() {
        ScriptedClient client = new ScriptedClient()
                .turn(spawn("slow", "executor", "text", "never finish"),
                        spawn("quick", "executor", "text", "answer now"), finish());
        List<String> progress = new CopyOnWriteArrayList<>();

        ModelReply<String> response = run(client, limits(Integer.MAX_VALUE, 1), "m", "p", progress::add);

        assertTrue(response.data().contains("done: answer now"));
        assertTrue(response.data().contains("Timeout: worker 'slow' did not finish its task within 1s, so it has no answer."));
        assertTrue(progress.contains("slow timed out after 1s."));
    }

    @Test
    void aSessionNeverHasMoreThanTenAgentsAndFiveAtOnce() {
        ScriptedClient client = new ScriptedClient();
        for (int turn = 0; turn < 5; turn++) {
            String prefix = "t" + turn + "-";
            client.turn(IntStream.range(0, 8).mapToObj(i -> spawn(prefix + i, "executor", "text", prefix + i)).toArray(ToolCall[]::new));
        }
        ModelReply<String> response = run(client, Integer.MAX_VALUE);
        assertEquals(10, client.agentModels.size());
        assertEquals(2, client.managerCalls);
        assertTrue(response.data().contains("only the first 5 agents of a turn run"));
    }

    @Test
    void aNumericLimitStopsTheManager() {
        ScriptedClient client = new ScriptedClient()
                .turn(spawn("a", "executor", "text", "one"))
                .turn(spawn("b", "executor", "text", "two"))
                .turn(spawn("c", "executor", "text", "three"));

        ModelReply<String> response = run(client, 2);

        assertEquals(2, client.managerCalls);
        assertTrue(response.data().contains("done: two"));
        assertTrue(!response.data().contains("done: three"));
    }
}
