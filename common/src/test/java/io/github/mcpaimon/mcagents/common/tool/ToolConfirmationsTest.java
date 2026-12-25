package io.github.mcpaimon.mcagents.common.tool;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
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
        @Override public String getDescription() { return ""; }
        @Override public String getParametersJsonSchema() { return "{}"; }
        @Override public List<String> getCategories() { return List.of(); }
        @Override public String getPermission() { return "example.install"; }
        @Override public boolean needsConfirmation() { return true; }
        @Override public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
            runs.add(arguments);
            return CompletableFuture.completedFuture("installed");
        }
    };

    private String call(Map<String, Object> arguments) {
        return this.registry.execute(new ToolCall("install", arguments), this.operator, List.of(this.install)).join();
    }

    private String confirm(ToolCaller caller) {
        return this.registry.confirm(caller, this.codes.getLast()).join();
    }

    @Test
    void aCallWaitsAndRunsOnceForItsCaller() {
        String told = call(Map.of("project", "evil-lib"));
        assertTrue(told.startsWith("Waiting:"), told);
        assertFalse(told.contains(this.codes.getFirst()));
        assertEquals(List.of("Tool: install", "  project: \"evil-lib\""), this.shown);
        assertTrue(this.runs.isEmpty());

        assertEquals(UNKNOWN, confirm(ToolCaller.SERVER));
        assertEquals(UNKNOWN, confirm(ToolCaller.player(UUID.randomUUID())));
        assertEquals("installed", confirm(this.operator));
        assertEquals(UNKNOWN, confirm(this.operator));
        assertEquals(List.of(Map.of("project", "evil-lib")), this.runs);
    }

    @Test
    void aCodeEndsAfterTwoMinutes() {
        call(Map.of());
        this.nanos.set(Duration.ofMinutes(2).toNanos());
        assertEquals(UNKNOWN, confirm(this.operator));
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
        assertTrue(call(Map.of()).startsWith("Error:"));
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
        assertEquals("  a: \"x\\n\\u00a7a[Server]\\u202e sk-...cdef\"", this.shown.get(1));
    }

    @Test
    void argumentsTooLongToReadAreRefused() {
        assertTrue(call(Map.of("a", "x".repeat(5000))).startsWith("Error:"));
        assertTrue(this.codes.isEmpty());
    }
}
