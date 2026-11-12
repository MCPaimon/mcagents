package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.AIResponse;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.AIWorkflowResult;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.IAIWorkflowClient;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.ToolCall;
import io.github.mcpaimon.mcagents.tools.AITool;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves that a manager hands every piece of work to agents, keeps ids unique
 * within its session, refuses unavailable modalities, reports progress, and
 * stops on {@code finish_task}.
 */
class AgentManagerTest {

    private static final AIPlatform PLATFORM = new AIPlatform(1, "OpenRouter", "https://openrouter.ai/api/v1", null, null);
    private static final AIAccount ACCOUNT = new AIAccount("player", "uuid", 1, "key", null, null);

    /**
     * A client whose manager turns are scripted and whose every other call
     * answers at once, costing one token each.
     */
    private static final class ScriptedClient implements IAIWorkflowClient {

        private final Deque<List<ToolCall>> managerTurns = new ArrayDeque<>();
        private final List<String> agentModels = new CopyOnWriteArrayList<>();
        private int managerCalls;

        ScriptedClient turn(ToolCall... calls) {
            this.managerTurns.add(List.of(calls));
            return this;
        }

        @Override
        public CompletableFuture<AIWorkflowResult<List<String>>> decideCategories(AIPlatform platform, String modelId, AIAccount account, String prompt, Map<String, String> categories) {
            return CompletableFuture.completedFuture(new AIWorkflowResult<>(List.of(), 1, 0, 1));
        }

        @Override
        public CompletableFuture<AIWorkflowResult<List<ToolCall>>> decideTools(AIPlatform platform, String modelId, AIAccount account, String prompt, List<AITool> tools) {
            boolean manager = tools.stream().anyMatch(tool -> tool.getName().equals("spawn_agent"));
            if (!manager) {
                return CompletableFuture.completedFuture(new AIWorkflowResult<>(List.of(), 1, 0, 1));
            }
            this.managerCalls++;
            List<ToolCall> calls = this.managerTurns.isEmpty() ? List.of() : this.managerTurns.poll();
            return CompletableFuture.completedFuture(new AIWorkflowResult<>(calls, 1, 0, 1));
        }

        @Override
        public CompletableFuture<AIResponse> generateFinalSummary(AIPlatform platform, String modelId, AIAccount account, String originalPrompt, String toolResults) {
            if (originalPrompt.startsWith("You are a ")) {
                if (originalPrompt.endsWith("never finish")) {
                    return new CompletableFuture<>();
                }
                this.agentModels.add(modelId);
                String task = originalPrompt.substring(originalPrompt.indexOf("Task:\n") + 6);
                return CompletableFuture.completedFuture(new AIResponse("done: " + task, 1, 1, 2));
            }
            return CompletableFuture.completedFuture(new AIResponse("ANSWER\n" + toolResults, 1, 1, 2));
        }
    }

    private static ToolCall spawn(String id, String type, String modality, String task) {
        return new ToolCall("spawn_agent", Map.of("agent-id", id, "type", type, "modality", modality, "task", task));
    }

    private static ToolCall finish() {
        return new ToolCall("finish_task", Map.of());
    }

    private static AIWorkflowEngine engine(IAIWorkflowClient client, int maxIterations) {
        Logger logger = Logger.getLogger("test");
        return new AIWorkflowEngine(client, new ToolRegistry(logger), new CategoryRegistry(logger), maxIterations);
    }

    @Test
    void managerAssignsAgentsInParallelAndAnswersFromTheirReports() {
        ScriptedClient client = new ScriptedClient()
                .turn(spawn("executor-1", "executor", "text", "find the time"),
                        spawn("analyzer-1", "analyzer", "rerank", "rank the shops"))
                .turn(finish());
        AIWorkflowEngine engine = engine(client, Integer.MAX_VALUE);
        engine.setModalityModel("rerank", "cohere/rerank");
        List<String> progress = new CopyOnWriteArrayList<>();

        AIResponse response = engine.run(PLATFORM, "openai/gpt-5", ACCOUNT, "What time is it and which shop is best?", null, progress::add).join();

        assertTrue(response.content().startsWith("ANSWER"));
        assertTrue(response.content().contains("--- Report from agent 'executor-1' (executor, text) ---\ndone: find the time"));
        assertTrue(response.content().contains("--- Report from agent 'analyzer-1' (analyzer, rerank) ---\ndone: rank the shops"));
        assertTrue(client.agentModels.containsAll(List.of("openai/gpt-5", "cohere/rerank")));
        assertEquals(2, client.managerCalls);
        assertTrue(progress.contains("Assigned executor-1 (executor, text): find the time"));
        assertTrue(progress.contains("analyzer-1 finished its task."));
        // Two manager turns, two agents (a summary each: with no usable tool there is
        // no category pass to pay for), and the answer.
        assertEquals(2 + 2 * 2 + 2, response.totalTokens());
    }

    @Test
    void anAgentIdIsNeverReusedWithinASession() {
        ScriptedClient client = new ScriptedClient()
                .turn(spawn("a", "executor", "text", "one"))
                .turn(spawn("a", "executor", "text", "two"), finish());

        AIResponse response = engine(client, Integer.MAX_VALUE).run(PLATFORM, "m", ACCOUNT, "p", null, null).join();

        assertTrue(response.content().contains("done: one"));
        assertTrue(response.content().contains("agent-id 'a' is already used in this session"));
    }

    @Test
    void anUnavailableModalityIsAnsweredWithoutSpawning() {
        ScriptedClient client = new ScriptedClient()
                .turn(spawn("g", "generator", "image", "draw a castle"), finish());

        AIResponse response = engine(client, Integer.MAX_VALUE).run(PLATFORM, "m", ACCOUNT, "p", null, null).join();

        assertTrue(response.content().contains("This image service is not available."));
        assertTrue(client.agentModels.isEmpty());
    }

    @Test
    void aManagerThatAssignsNothingStillNeverWorksByItself() {
        ScriptedClient client = new ScriptedClient();
        List<String> progress = new CopyOnWriteArrayList<>();

        AIResponse response = engine(client, Integer.MAX_VALUE).run(PLATFORM, "m", ACCOUNT, "say hi", null, progress::add).join();

        assertTrue(response.content().contains("--- Report from agent 'executor-1' (executor, text) ---\ndone: say hi"));
        assertTrue(progress.contains("Assigned executor-1 (executor, text): say hi"));
    }

    @Test
    void aWorkerThatTimesOutReportsATimeoutBesideTheOtherAnswers() {
        ScriptedClient client = new ScriptedClient()
                .turn(spawn("slow", "executor", "text", "never finish"),
                        spawn("quick", "executor", "text", "answer now"), finish());
        AIWorkflowEngine engine = engine(client, Integer.MAX_VALUE);
        engine.setWorkerTimeout(1);
        List<String> progress = new CopyOnWriteArrayList<>();

        AIResponse response = engine.run(PLATFORM, "m", ACCOUNT, "p", null, progress::add).join();

        assertTrue(response.content().contains("done: answer now"));
        assertTrue(response.content().contains(AgentManager.timeoutReport("slow", 1)));
        assertTrue(progress.contains("slow timed out after 1s."));
    }

    @Test
    void aNumericLimitStopsTheManager() {
        ScriptedClient client = new ScriptedClient()
                .turn(spawn("a", "executor", "text", "one"))
                .turn(spawn("b", "executor", "text", "two"))
                .turn(spawn("c", "executor", "text", "three"));

        AIResponse response = engine(client, 2).run(PLATFORM, "m", ACCOUNT, "p", null, null).join();

        assertEquals(2, client.managerCalls);
        assertTrue(response.content().contains("done: two"));
        assertTrue(!response.content().contains("done: three"));
    }
}
