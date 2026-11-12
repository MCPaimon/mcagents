package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.AIResponse;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.AIWorkflowResult;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.IAIWorkflowClient;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.ToolCall;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.tools.ToolAccess;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves that a tool the account may not use is never offered to the AI,
 * never costs a category, and is refused if the AI asks for it anyway.
 */
class ToolAccessFilteringTest {

    private static final Logger LOGGER = Logger.getLogger("test");
    private static final AIPlatform PLATFORM = new AIPlatform(1, "OpenRouter", "https://openrouter.ai/api/v1", null, null);
    private static final AIAccount PLAYER = new AIAccount("player", "uuid", 1, "key", null, null);

    /** A tool that answers with its own name. */
    private record StubTool(String name, String category, String permission) implements AITool {
        @Override public String getName() { return name; }
        @Override public String getDescription() { return name + " description"; }
        @Override public String getParametersJsonSchema() { return "{\"type\":\"object\"}"; }
        @Override public List<String> getCategories() { return List.of(category); }
        @Override public String getPermission() { return permission != null ? permission : AITool.super.getPermission(); }
        @Override public CompletableFuture<String> execute(Map<String, Object> arguments, AIAccount account) {
            return CompletableFuture.completedFuture("ran " + name);
        }
    }

    /** Grants only the listed nodes. */
    private static ToolAccess granting(String... nodes) {
        Set<String> granted = Set.of(nodes);
        return (account, tool) -> granted.contains(ToolAccess.permissionOf(tool));
    }

    /** Records what the funnel offered, and selects everything it is offered. */
    private static final class RecordingClient implements IAIWorkflowClient {
        final List<Map<String, String>> offeredCategories = new CopyOnWriteArrayList<>();
        final List<List<String>> offeredTools = new CopyOnWriteArrayList<>();
        final List<ToolCall> callsToMake;
        private boolean called;

        RecordingClient(ToolCall... callsToMake) {
            this.callsToMake = List.of(callsToMake);
        }

        @Override
        public CompletableFuture<AIWorkflowResult<List<String>>> decideCategories(AIPlatform platform, String modelId, AIAccount account, String prompt, Map<String, String> categories) {
            offeredCategories.add(Map.copyOf(categories));
            return CompletableFuture.completedFuture(new AIWorkflowResult<>(new ArrayList<>(categories.keySet()), 1, 0, 1));
        }

        @Override
        public CompletableFuture<AIWorkflowResult<List<String>>> selectTools(AIPlatform platform, String modelId, AIAccount account, String prompt, List<AITool> tools) {
            return CompletableFuture.completedFuture(new AIWorkflowResult<>(tools.stream().map(AITool::getName).toList(), 1, 0, 1));
        }

        @Override
        public CompletableFuture<AIWorkflowResult<List<ToolCall>>> decideTools(AIPlatform platform, String modelId, AIAccount account, String prompt, List<AITool> tools) {
            offeredTools.add(tools.stream().map(AITool::getName).toList());
            List<ToolCall> calls = called ? List.of() : callsToMake;
            called = true;
            return CompletableFuture.completedFuture(new AIWorkflowResult<>(calls, 1, 0, 1));
        }

        @Override
        public CompletableFuture<AIResponse> generateFinalSummary(AIPlatform platform, String modelId, AIAccount account, String originalPrompt, String toolResults) {
            return CompletableFuture.completedFuture(new AIResponse(toolResults, 1, 1, 2));
        }
    }

    private static ToolRegistry registry(ToolAccess access, AITool... tools) {
        ToolRegistry registry = new ToolRegistry(LOGGER);
        for (AITool tool : tools) {
            registry.register(tool);
        }
        registry.setAccess(access);
        return registry;
    }

    private static CategoryRegistry categories() {
        CategoryRegistry categories = new CategoryRegistry(LOGGER);
        categories.register("economy", "Money");
        categories.register("admin", "Server administration");
        return categories;
    }

    private static final AITool BALANCE = new StubTool("get_balance", "economy", null);
    private static final AITool INSTALL = new StubTool("install_plugin", "admin", "example.install");

    @Test
    void aToolWithoutItsOwnNodeGetsTheDerivedOne() {
        assertEquals("mcpaimon.mcagents.tool.get_balance", ToolAccess.permissionOf(BALANCE));
        assertEquals("example.install", ToolAccess.permissionOf(INSTALL));
    }

    @Test
    void aToolThatCannotAnswerFallsBackToTheDerivedNode() {
        AITool legacy = new StubTool("legacy_tool", "economy", " ");
        AITool throwing = new AITool() {
            @Override public String getName() { return "old_proxy"; }
            @Override public String getDescription() { return ""; }
            @Override public String getParametersJsonSchema() { return "{}"; }
            @Override public List<String> getCategories() { return List.of(); }
            @Override public String getPermission() { throw new UnsupportedOperationException("old proxy"); }
            @Override public CompletableFuture<String> execute(Map<String, Object> arguments, AIAccount account) { return null; }
        };
        assertEquals("mcpaimon.mcagents.tool.legacy_tool", ToolAccess.permissionOf(legacy));
        assertEquals("mcpaimon.mcagents.tool.old_proxy", ToolAccess.permissionOf(throwing));
    }

    @Test
    void availableKeepsOnlyUsableTools() {
        ToolRegistry registry = registry(granting("mcpaimon.mcagents.tool.get_balance"), BALANCE, INSTALL);

        assertEquals(List.of(BALANCE), registry.available(PLAYER));
        assertEquals(2, registry.all().size());
    }

    @Test
    void aToolTheAccountMayNotUseIsRefusedWhenRun() {
        ToolRegistry registry = registry(granting("mcpaimon.mcagents.tool.get_balance"), BALANCE, INSTALL);

        assertEquals("ran get_balance", registry.execute("get_balance", Map.of(), PLAYER).join());
        String refused = registry.execute("install_plugin", Map.of(), PLAYER).join();
        assertTrue(refused.startsWith("Error: Access Denied."));
        assertTrue(refused.contains("example.install"));
    }

    @Test
    void aPolicyThatThrowsDenies() {
        ToolRegistry registry = registry((account, tool) -> { throw new IllegalStateException("boom"); }, BALANCE);

        assertTrue(registry.available(PLAYER).isEmpty());
    }

    @Test
    void theFunnelNeverOffersAnUnusableToolOrItsCategory() {
        RecordingClient client = new RecordingClient(new ToolCall("install_plugin", Map.of()));
        ToolRegistry registry = registry(granting("mcpaimon.mcagents.tool.get_balance"), BALANCE, INSTALL);
        AgentWorkflow workflow = new AgentWorkflow(client, registry, categories(), 3);

        AIResponse response = workflow.run(PLATFORM, "m", PLAYER, "p", null, null).join();

        assertEquals(Set.of("economy"), client.offeredCategories.getFirst().keySet());
        assertTrue(client.offeredTools.stream().noneMatch(offered -> offered.contains("install_plugin")));
        assertTrue(client.offeredTools.getFirst().contains("get_balance"));
        // The AI asked for the hidden tool anyway: it is refused, not run.
        assertTrue(response.content().contains("Error: Access Denied."));
        assertFalse(response.content().contains("ran install_plugin"));
    }

    @Test
    void noUsableToolMeansNoCategoryCall() {
        RecordingClient client = new RecordingClient();
        ToolRegistry registry = registry(granting(), BALANCE, INSTALL);
        AgentWorkflow workflow = new AgentWorkflow(client, registry, categories(), 3);

        AIResponse response = workflow.run(PLATFORM, "m", PLAYER, "p", null, null).join();

        assertTrue(client.offeredCategories.isEmpty());
        assertTrue(client.offeredTools.isEmpty());
        assertEquals(2, response.totalTokens());
    }

    @Test
    void aRestrictedRunDropsProvidedToolsTheAccountMayNotUse() {
        RecordingClient client = new RecordingClient();
        ToolRegistry registry = registry(granting("mcpaimon.mcagents.tool.get_balance"));
        AgentWorkflow workflow = new AgentWorkflow(client, registry, categories(), 3);

        workflow.run(PLATFORM, "m", PLAYER, "p", List.of(BALANCE, INSTALL), null).join();

        List<String> offered = client.offeredTools.getFirst();
        assertTrue(offered.contains("get_balance"));
        assertFalse(offered.contains("install_plugin"));
    }

    @Test
    void theRegistrationListenerHearsEarlierAndLaterTools() {
        ToolRegistry registry = new ToolRegistry(LOGGER);
        registry.register(BALANCE);
        List<String> heard = new CopyOnWriteArrayList<>();

        registry.setRegistrationListener(tool -> heard.add(tool.getName()));
        registry.register(INSTALL);

        assertEquals(List.of("get_balance", "install_plugin"), heard);
    }
}
