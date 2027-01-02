package io.github.mcpaimon.mcagents.common.tool;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.common.client.ToolCall;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Whatever a tool of another plugin does, the agent gets a text and the run goes on. */
class ToolRegistryTest {

    private final List<AgentTool> declared = new ArrayList<>();
    private final ToolRegistry registry =
            new ToolRegistry(Logger.getLogger("test"), (caller, tool) -> true, this.declared::add,
                    new ToolConfirmations((asked, code, lines) -> false));

    private record StubTool(Supplier<CompletableFuture<String>> work, List<String> categories) implements AgentTool {
        StubTool(Supplier<CompletableFuture<String>> work) {
            this(work, List.of());
        }

        @Override public String getName() { return "stub"; }
        @Override public String getDescription() { return ""; }
        @Override public String getParametersJsonSchema() { return "{}"; }
        @Override public List<String> getCategories() { return this.categories; }
        @Override public String getPermission() { return "example.stub"; }
        @Override public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) { return this.work.get(); }
    }

    private String run(Supplier<CompletableFuture<String>> work) {
        this.registry.register(new StubTool(work));
        return this.registry.execute(new ToolCall("stub", null), ToolCaller.SERVER, AgentMode.FILTER, List.of()).join();
    }

    @Test
    void aToolThatBreaksAnswersWithAnError() {
        assertEquals("fine", run(() -> CompletableFuture.completedFuture("fine")));
        assertEquals("Error: Tool 'stub' failed: boom", run(() -> { throw new IllegalStateException("boom"); }));
        assertEquals("Error: Tool 'stub' failed: gone/Missing", run(() -> { throw new NoClassDefFoundError("gone/Missing"); }));
        assertEquals("Error: Tool 'stub' failed: down",
                run(() -> CompletableFuture.supplyAsync(() -> { throw new IllegalStateException("down"); })));
        assertEquals("Error: Tool 'stub' returned nothing.", run(() -> null));
        assertEquals("Error: Tool 'stub' returned nothing.", run(() -> CompletableFuture.completedFuture(null)));
    }

    @Test
    void toolsAreListedByCategoryAsTheyRegistered() {
        AgentTool reward = new StubTool(() -> null, List.of(AgentTool.REWARD_CATEGORY));
        this.registry.register(reward);
        assertEquals(List.of(reward), this.registry.ofCategory(AgentTool.REWARD_CATEGORY));
        assertEquals(List.of(), this.registry.ofCategory("other"));
    }

    @Test
    void anUnknownToolAnswersWithAnError() {
        assertEquals("Error: Unknown Tool 'missing'",
                this.registry.execute(new ToolCall("missing", Map.of()), ToolCaller.SERVER, AgentMode.FILTER, List.of()).join());
    }

    @Test
    void registeringAgainReplacesTheToolAndDeclaresBoth() {
        AgentTool first = new StubTool(() -> null);
        AgentTool second = new StubTool(() -> CompletableFuture.completedFuture("second"));
        this.registry.register(first);
        this.registry.register(second);
        assertSame(second, this.registry.find("stub").orElseThrow());
        assertEquals(1, this.registry.all().size());
        assertEquals(2, this.declared.size());
    }
}
