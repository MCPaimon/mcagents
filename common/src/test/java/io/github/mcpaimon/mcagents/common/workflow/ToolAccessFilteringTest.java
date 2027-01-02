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
import io.github.mcpaimon.mcagents.tools.ToolAccess;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves that a tool the account may not use is never offered to the AI,
 * never costs a category, and is refused if the AI asks for it anyway.
 */
class ToolAccessFilteringTest {

    private static final ToolCaller PLAYER = new ToolCaller("player", "uuid");
    private static final Logger LOGGER = Logger.getLogger("test");

    /** A tool that answers with its own name. */
    private record StubTool(String name, String category, String permission) implements AgentTool {
        @Override public String getName() { return name; }
        @Override public String getDescription() { return name + " description"; }
        @Override public String getParametersJsonSchema() { return "{\"type\":\"object\"}"; }
        @Override public List<String> getCategories() { return List.of(category); }
        @Override public String getPermission() { return permission; }
        @Override public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
            return CompletableFuture.completedFuture("ran " + name);
        }
    }

    /** Grants only the listed nodes. */
    private static ToolAccess granting(String... nodes) {
        Set<String> granted = Set.of(nodes);
        return (account, tool) -> granted.contains(ToolAccess.permissionOf(tool));
    }

    /** Records what the funnel offered, and selects everything it is offered. */
    private static class RecordingClient implements ModelClient {
        final List<Map<String, String>> offeredCategories = new CopyOnWriteArrayList<>();
        final List<List<String>> offeredTools = new CopyOnWriteArrayList<>();
        final List<ToolCall> callsToMake;
        private boolean called;

        RecordingClient(ToolCall... callsToMake) {
            this.callsToMake = List.of(callsToMake);
        }

        @Override
        public CompletableFuture<ModelReply<List<String>>> selectCategories(ModelAccess access, String prompt, Map<String, String> categories) {
            offeredCategories.add(Map.copyOf(categories));
            return ScriptedAnswers.decision(new ArrayList<>(categories.keySet()));
        }

        @Override
        public CompletableFuture<ModelReply<List<String>>> selectTools(ModelAccess access, String prompt, List<AgentTool> tools) {
            return ScriptedAnswers.decision(tools.stream().map(AgentTool::getName).toList());
        }

        @Override
        public CompletableFuture<ModelReply<List<ToolCall>>> decideTools(ModelAccess access, String prompt, List<AgentTool> tools) {
            offeredTools.add(tools.stream().map(AgentTool::getName).toList());
            List<ToolCall> calls = called ? List.of() : callsToMake;
            called = true;
            return ScriptedAnswers.decision(calls);
        }

        @Override
        public CompletableFuture<ModelReply<String>> answer(ModelAccess access, String prompt, String results) {
            return ScriptedAnswers.answer(results);
        }
    }

    private static AgentTask task(List<AgentTool> tools) {
        return task(tools, 3, new FollowUps(), () -> false);
    }

    private static AgentTask task(List<AgentTool> tools, int iterations, FollowUps followUps, BooleanSupplier stopped) {
        return new AgentTask(new ModelAccess("https://openrouter.ai/api/v1", "m", "key", () -> CompletableFuture.completedFuture("key"), ""), PLAYER, AgentMode.FILTER, "p", tools,
                List.of(), iterations, followUps, stopped);
    }

    private static ToolRegistry registry(ToolAccess access, AgentTool... tools) {
        ToolRegistry registry = new ToolRegistry(LOGGER, access, tool -> { },
                        new ToolConfirmations((asked, code, lines) -> false));
        for (AgentTool tool : tools) {
            registry.register(tool);
        }
        return registry;
    }

    private static CategoryRegistry categories() {
        CategoryRegistry categories = new CategoryRegistry(LOGGER, (id, description) -> { });
        categories.register("economy", "Money");
        categories.register("admin", "Server administration");
        return categories;
    }

    private static final AgentTool BALANCE = new StubTool("get_balance", "economy", null);
    private static final AgentTool INSTALL = new StubTool("install_plugin", "admin", "example.install");

    @Test
    void aToolWithoutItsOwnNodeGetsTheDerivedOne() {
        assertEquals("mcpaimon.mcagents.tool.get_balance", ToolAccess.permissionOf(BALANCE));
        assertEquals("example.install", ToolAccess.permissionOf(INSTALL));
    }

    @Test
    void aBlankNodeCountsAsNone() {
        AgentTool blank = new StubTool("blank_tool", "economy", " ");
        assertEquals("mcpaimon.mcagents.tool.blank_tool", ToolAccess.permissionOf(blank));
    }

    @Test
    void availableKeepsOnlyUsableTools() {
        ToolRegistry registry = registry(granting("mcpaimon.mcagents.tool.get_balance"), BALANCE, INSTALL);

        assertEquals(List.of(BALANCE), registry.usable(registry.all(), PLAYER));
        assertEquals(2, registry.all().size());
    }

    @Test
    void aToolTheAccountMayNotUseIsRefusedWhenRun() {
        ToolRegistry registry = registry(granting("mcpaimon.mcagents.tool.get_balance"), BALANCE, INSTALL);

        assertEquals("ran get_balance", registry.execute(new ToolCall("get_balance", Map.of()), PLAYER, AgentMode.FILTER, List.of()).join());
        String refused = registry.execute(new ToolCall("install_plugin", Map.of()), PLAYER, AgentMode.FILTER, List.of()).join();
        assertTrue(refused.startsWith("Error: Access Denied."));
        assertTrue(refused.contains("example.install"));
    }

    @Test
    void aPolicyThatThrowsDenies() {
        ToolRegistry registry = registry((account, tool) -> { throw new IllegalStateException("boom"); }, BALANCE);

        assertTrue(registry.usable(registry.all(), PLAYER).isEmpty());
    }

    @Test
    void theFunnelNeverOffersAnUnusableToolOrItsCategory() {
        RecordingClient client = new RecordingClient(new ToolCall("install_plugin", Map.of()));
        ToolRegistry registry = registry(granting("mcpaimon.mcagents.tool.get_balance"), BALANCE, INSTALL);
        AgentWorkflow workflow = new AgentWorkflow(client, registry, categories());

        ModelReply<String> response = workflow.run(task(null)).join();

        assertEquals(Set.of("economy"), client.offeredCategories.getFirst().keySet());
        assertTrue(client.offeredTools.stream().noneMatch(offered -> offered.contains("install_plugin")));
        assertTrue(client.offeredTools.getFirst().contains("get_balance"));
        // The AI asked for the hidden tool anyway: it is refused, not run.
        assertTrue(response.data().contains("Error: Access Denied."));
        assertFalse(response.data().contains("ran install_plugin"));
    }

    @Test
    void noUsableToolMeansNoCategoryCall() {
        RecordingClient client = new RecordingClient();
        ToolRegistry registry = registry(granting(), BALANCE, INSTALL);
        AgentWorkflow workflow = new AgentWorkflow(client, registry, categories());

        ModelReply<String> response = workflow.run(task(null)).join();

        assertTrue(client.offeredCategories.isEmpty());
        assertTrue(client.offeredTools.isEmpty());
        assertEquals(2, response.usage().total());
    }

    @Test
    void aRestrictedRunDropsProvidedToolsTheAccountMayNotUse() {
        RecordingClient client = new RecordingClient();
        ToolRegistry registry = registry(granting("mcpaimon.mcagents.tool.get_balance"));
        AgentWorkflow workflow = new AgentWorkflow(client, registry, categories());

        workflow.run(task(List.of(BALANCE, INSTALL))).join();

        List<String> offered = client.offeredTools.getFirst();
        assertTrue(offered.contains("get_balance"));
        assertFalse(offered.contains("install_plugin"));
    }

    @Test
    void aRequestThatNamesItsToolsGetsTheGeneralOnesToo() {
        AgentTool find = new StubTool("find_player", ToolRegistry.GENERAL, null);
        ToolRegistry registry = registry((caller, tool) -> true, BALANCE, find);

        assertEquals(List.of(INSTALL, find), registry.withGeneral(List.of(INSTALL)));
        assertEquals(List.of(), registry.withGeneral(List.of()));
        assertEquals(null, registry.withGeneral(null));
    }

    @Test
    void aStoppedAgentRunsNoToolButReportsItsTokens() {
        AtomicBoolean stopped = new AtomicBoolean();
        RecordingClient client = new RecordingClient(new ToolCall("get_balance", Map.of())) {
            @Override
            public CompletableFuture<ModelReply<List<ToolCall>>> decideTools(ModelAccess access, String prompt, List<AgentTool> tools) {
                stopped.set(true);
                return super.decideTools(access, prompt, tools);
            }
        };
        AgentWorkflow workflow = new AgentWorkflow(client, registry((caller, tool) -> true), categories());
        ModelReply<String> response = workflow.run(task(List.of(BALANCE), 3, new FollowUps(), stopped::get)).join();
        assertEquals("", response.data());
        assertEquals(1, response.usage().total());
    }

    @Test
    void aRestrictedRunRefusesARegisteredToolItWasNotGiven() {
        RecordingClient client = new RecordingClient(new ToolCall("install_plugin", Map.of()));
        ToolRegistry registry = registry((caller, tool) -> true, BALANCE, INSTALL);
        AgentWorkflow workflow = new AgentWorkflow(client, registry, categories());

        ModelReply<String> response = workflow.run(task(List.of(BALANCE))).join();

        assertTrue(response.data().contains("Error: Unknown Tool 'install_plugin'"), response.data());
        assertFalse(response.data().contains("ran install_plugin"));
    }

    @Test
    void anAgentWithoutALimitThatRepeatsItselfIsStopped() {
        RecordingClient client = new RecordingClient() {
            @Override
            public CompletableFuture<ModelReply<List<ToolCall>>> decideTools(ModelAccess access, String prompt, List<AgentTool> tools) {
                super.decideTools(access, prompt, tools);
                return ScriptedAnswers.decision(List.of(new ToolCall("get_balance", Map.of())));
            }
        };
        AgentWorkflow workflow = new AgentWorkflow(client, registry((caller, tool) -> true), categories());

        workflow.run(task(List.of(BALANCE), Integer.MAX_VALUE, new FollowUps(), () -> false)).join();

        assertEquals(3, client.offeredTools.size());
    }

    @Test
    void aMessageAddedWhileTheAgentWorksIsAnsweredToo() {
        FollowUps followUps = new FollowUps();
        List<String> prompts = new CopyOnWriteArrayList<>();
        RecordingClient client = new RecordingClient() {
            @Override
            public CompletableFuture<ModelReply<List<ToolCall>>> decideTools(ModelAccess access, String prompt, List<AgentTool> tools) {
                prompts.add(prompt);
                if (prompts.size() == 1) {
                    assertTrue(followUps.offer("and the shop"));
                }
                return super.decideTools(access, prompt, tools);
            }
        };
        AgentWorkflow workflow = new AgentWorkflow(client, registry((caller, tool) -> true), categories());

        workflow.run(task(List.of(BALANCE), 1, followUps, () -> false)).join();

        assertEquals(2, prompts.size());
        assertTrue(prompts.get(1).contains("and the shop"));
        assertFalse(followUps.offer("too late"));
    }
}
