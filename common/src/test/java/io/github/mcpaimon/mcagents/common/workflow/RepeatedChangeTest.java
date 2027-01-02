package io.github.mcpaimon.mcagents.common.workflow;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.FollowUps;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.common.client.ModelAccess;
import io.github.mcpaimon.mcagents.common.client.ModelClient;
import io.github.mcpaimon.mcagents.common.client.ModelReply;
import io.github.mcpaimon.mcagents.common.client.ToolCall;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolConfirmations;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An AI that asks for a change it already made must not give a player the same thing twice. */
class RepeatedChangeTest {

    private static final Logger LOGGER = Logger.getLogger("test");

    private final List<Object> ran = new ArrayList<>();
    private final List<String> prompts = new ArrayList<>();
    private String answer = "Gave it.";

    /** Gives a backpack, and writes down each time it runs. */
    private final class Give implements AgentTool {
        private final boolean changes;

        Give(boolean changes) {
            this.changes = changes;
        }

        @Override public String getName() { return "give"; }
        @Override public String getDescription() { return "Gives a backpack."; }
        @Override public String getParametersJsonSchema() { return "{\"type\":\"object\"}"; }
        @Override public List<String> getCategories() { return List.of("backpack"); }
        @Override public String getPermission() { return null; }
        @Override public boolean needsConfirmation() { return this.changes; }
        @Override public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
            ran.add(arguments.get("size"));
            return CompletableFuture.completedFuture(answer);
        }
    }

    private static ToolCall give(Object size) {
        return new ToolCall("give", Map.of("player", "Owen", "size", size));
    }

    /** Runs an agent whose AI asks for the given rounds, then for nothing. */
    @SafeVarargs
    private String run(boolean changes, List<ToolCall>... rounds) {
        ModelClient client = new ModelClient() {
            @Override
            public CompletableFuture<ModelReply<List<String>>> selectCategories(ModelAccess access, String prompt, Map<String, String> categories) {
                throw new UnsupportedOperationException();
            }

            @Override
            public CompletableFuture<ModelReply<List<String>>> selectTools(ModelAccess access, String prompt, List<AgentTool> tools) {
                throw new UnsupportedOperationException();
            }

            @Override
            public CompletableFuture<ModelReply<List<ToolCall>>> decideTools(ModelAccess access, String prompt, List<AgentTool> tools) {
                prompts.add(prompt);
                return ScriptedAnswers.decision(prompts.size() <= rounds.length ? rounds[prompts.size() - 1] : List.of());
            }

            @Override
            public CompletableFuture<ModelReply<String>> answer(ModelAccess access, String prompt, String results) {
                return ScriptedAnswers.answer(results);
            }
        };
        ToolRegistry registry = new ToolRegistry(LOGGER, (caller, tool) -> true, tool -> { },
                new ToolConfirmations((asked, code, lines) -> false));
        ModelAccess access = new ModelAccess("https://openrouter.ai/api/v1", "m", "key",
                () -> CompletableFuture.completedFuture("key"), "");
        return new AgentWorkflow(client, registry, new CategoryRegistry(LOGGER, (id, description) -> { }))
                .run(new AgentTask(access, new ToolCaller("player", "uuid"), AgentMode.AGENTIC, "one of 2 rows and one of 6 rows",
                        List.of(new Give(changes)), List.of(), 5, new FollowUps(), () -> false)).join().data();
    }

    @Test
    void aChangeThatWorkedIsNotRunAgain() {
        String results = run(true, List.of(give(18), give(54)), List.of(give("18"), give(54.0)));

        assertEquals(List.of(18, 54), this.ran);
        assertTrue(results.contains("Already done earlier"), results);
    }

    @Test
    void aChangeIsNotRunAgainAfterAnotherOne() {
        run(true, List.of(give(18)), List.of(give(54)), List.of(give(18)), List.of(give(54)));

        assertEquals(List.of(18, 54), this.ran);
    }

    @Test
    void twoOfTheSameInOneRoundBothRun() {
        run(true, List.of(give(18), give(18)));

        assertEquals(List.of(18, 18), this.ran);
    }

    @Test
    void aChangeThatFailedMayBeTriedAgain() {
        this.answer = "Error: That player is not online.";
        run(true, List.of(give(18)), List.of(give(18)));

        assertEquals(List.of(18, 18), this.ran);
    }

    @Test
    void aToolThatOnlyReadsMayReadAgain() {
        run(false, List.of(give(18)), List.of(give(18)));

        assertEquals(List.of(18, 18), this.ran);
    }

    @Test
    void theAiReadsWhatItAskedFor() {
        run(true, List.of(give(18)));

        assertTrue(this.prompts.get(1).contains("size=18"), this.prompts.get(1));
    }
}
