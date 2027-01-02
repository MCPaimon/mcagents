package io.github.mcpaimon.mcagents.common.tool;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.api.log.LogEntry;
import io.github.mcengine.mclibs.common.log.PluginLog;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.common.client.ToolCall;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A call that matters runs once, for the person it was shown to, and for nobody else. */
class ToolConfirmationsTest {

    private static final String UNKNOWN = "Error: No call of yours waits under this code. It may be older than 2 minutes.";

    private final ToolCaller operator = ToolCaller.player(UUID.randomUUID());
    private final List<String> codes = new ArrayList<>();
    private final List<String> shown = new ArrayList<>();
    private final List<Map<String, Object>> runs = new ArrayList<>();
    private final AtomicLong nanos = new AtomicLong();
    private final AtomicBoolean allowed = new AtomicBoolean(true);
    private final AtomicBoolean present = new AtomicBoolean(true);
    private final ToolRegistry registry = new ToolRegistry(Logger.getLogger("test"), (caller, tool) -> this.allowed.get(),
            tool -> { }, new ToolConfirmations((caller, code, lines) -> {
                this.codes.add(code);
                this.shown.addAll(lines);
                return this.present.get();
            }, this.nanos::get));

    private final AgentTool install = new AgentTool() {
        @Override public String getName() { return "install"; }
        @Override public String getDescription() { return "Install a project. Ask first."; }
        @Override public String getParametersJsonSchema() { return "{}"; }
        @Override public List<String> getCategories() { return List.of(); }
        @Override public String getPermission() { return "example.install"; }
        @Override public boolean needsConfirmation() { return true; }
        @Override public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
            runs.add(arguments);
            return CompletableFuture.completedFuture("installed");
        }
    };

    private CompletableFuture<String> call(Map<String, Object> arguments) {
        return this.registry.execute(new ToolCall("install", arguments), this.operator, AgentMode.FILTER, List.of(this.install));
    }

    private String confirm(ToolCaller caller) {
        return this.registry.confirm(caller, this.codes.getLast()).join();
    }

    @Test
    void aCallWaitsAndRunsOnceForItsCaller() {
        CompletableFuture<String> told = call(Map.of("project", "evil-lib"));
        assertFalse(told.isDone());
        assertEquals(List.of("Install a project.", "  Project: evil-lib"), this.shown);
        assertTrue(this.runs.isEmpty());

        assertEquals(UNKNOWN, confirm(ToolCaller.SERVER));
        assertEquals(UNKNOWN, confirm(ToolCaller.player(UUID.randomUUID())));
        assertEquals("installed", confirm(this.operator));
        assertEquals("installed", told.join(), "the AI goes on with the result");
        assertEquals(UNKNOWN, confirm(this.operator));
        assertEquals(List.of(Map.of("project", "evil-lib")), this.runs);
    }

    @Test
    void aCodeEndsAfterTwoMinutes() {
        CompletableFuture<String> told = call(Map.of());
        this.nanos.set(Duration.ofMinutes(2).toNanos());
        assertEquals(UNKNOWN, confirm(this.operator));
        assertTrue(told.join().startsWith("Error: 'install' did not run."));
    }

    @Test
    void eachStepIsRecordedWithoutArguments() {
        List<LogEntry> entries = new ArrayList<>();
        ToolRegistry logged = new ToolRegistry(Logger.getLogger("test"), (caller, tool) -> true, tool -> { },
                new ToolConfirmations((caller, code, lines) -> this.codes.add(code), PluginLog.to(entries::add)));
        logged.execute(new ToolCall("install", Map.of("project", "x")), this.operator, AgentMode.FILTER, List.of(this.install));
        logged.confirm(this.operator, this.codes.getLast()).join();
        assertEquals(List.of("tool.confirmation_requested", "tool.confirmation_confirmed"),
                entries.stream().map(LogEntry::type).toList());
        assertEquals(Map.of("tool", "install", "result", "ran"), entries.getLast().attributes());
    }

    @Test
    void aRefusedCallNeverRuns() {
        CompletableFuture<String> told = call(Map.of());
        assertFalse(this.registry.refuse(ToolCaller.SERVER, this.codes.getLast()));
        assertTrue(this.registry.refuse(this.operator, this.codes.getLast()));
        assertTrue(told.join().contains("refused"));
        assertEquals(UNKNOWN, confirm(this.operator));
        assertTrue(this.runs.isEmpty());
    }

    @Test
    void theModeDecidesWhatIsAsked() {
        ToolCall call = new ToolCall("install", Map.of());
        assertEquals("installed", this.registry.execute(call, this.operator, AgentMode.AGENTIC, List.of(this.install)).join());
        AgentTool harmless = new AgentTool() {
            @Override public String getPermission() { return "example.look"; }
            @Override public String getName() { return "look"; }
            @Override public String getDescription() { return ""; }
            @Override public String getParametersJsonSchema() { return "{}"; }
            @Override public List<String> getCategories() { return List.of(); }
            @Override public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
                return CompletableFuture.completedFuture("seen");
            }
        };
        ToolCall look = new ToolCall("look", Map.of());
        assertEquals("seen", this.registry.execute(look, this.operator, AgentMode.FILTER, List.of(harmless)).join());
        assertFalse(this.registry.execute(look, this.operator, AgentMode.MANUAL, List.of(harmless)).isDone());

        this.allowed.set(false);
        assertTrue(this.registry.execute(call, this.operator, AgentMode.AGENTIC, List.of(this.install)).join()
                .startsWith("Error: Access Denied."), "no mode replaces a permission");
    }

    @Test
    void thePermissionIsCheckedAgain() {
        call(Map.of());
        this.allowed.set(false);
        assertTrue(confirm(this.operator).startsWith("Error: Access Denied."));
        assertTrue(this.runs.isEmpty());
    }

    @Test
    void nobodyThereMeansNoWaitingCall() {
        this.present.set(false);
        assertTrue(call(Map.of()).join().startsWith("Error:"));
        assertEquals(UNKNOWN, confirm(this.operator));
    }

    @Test
    void theSameCallIsShownOnceAndOnlyFiveWait() {
        call(Map.of("n", 0));
        call(Map.of("n", 0));
        assertEquals(1, this.codes.size());
        for (int i = 1; i < 8; i++) {
            call(Map.of("n", i));
        }
        assertEquals(5, this.codes.size());
    }

    @Test
    void anArgumentCannotImitateAnotherLineOrShowAKey() {
        call(Map.of("a", "x\n§a[Server]\u202E sk-or-v1-0123456789abcdef"));
        assertEquals("  A: x \\u00a7a[Server]\\u202e sk-...cdef", this.shown.get(1));
    }

    @Test
    void valuesAreShownInWords() {
        call(Map.of("rewards", List.of(Map.of("display_name", "Zombie Slayer"), Map.of("amount", 2.0))));
        assertEquals(List.of("Install a project.", "  Rewards:", "    -", "      Display name: Zombie Slayer", "    -", "      Amount: 2"),
                this.shown);
    }

    @Test
    void argumentsTooLongToReadAreRefused() {
        assertTrue(call(Map.of("a", "x".repeat(5000))).join().startsWith("Error:"));
        assertTrue(this.codes.isEmpty());
    }
}
