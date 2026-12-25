package io.github.mcpaimon.mcagents.bukkit.tools.script;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.tool.ToolConfirmations;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScriptFolderTest {

    @TempDir
    Path data;

    private final ToolRegistry registry = new ToolRegistry(Logger.getLogger("test"), (caller, tool) -> true, tool -> { },
                        new ToolConfirmations((asked, code, lines) -> false));

    private void load() {
        new ScriptFolder(this.data.resolve("tools").toFile(), Logger.getLogger("test")).registerInto(this.registry::register);
    }

    @Test
    void aMissingFolderGetsWorkingExamples() {
        load();
        AgentTool weather = this.registry.find("get_weather").orElseThrow();
        assertEquals(List.of("climate"), weather.getCategories());
        assertEquals("mcpaimon.mcagents.tool.get_weather", weather.getPermission());
        assertTrue(weather.getParametersJsonSchema().startsWith("{") && weather.getParametersJsonSchema().endsWith("}"));
        assertTrue(this.registry.find("get_local_time").isPresent());
        assertTrue(Files.exists(this.data.resolve("tools/README.md")));
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void aScriptGetsTheArgumentsAsJson() throws IOException {
        Path folder = Files.createDirectories(this.data.resolve("tools/own"));
        Files.writeString(folder.resolve("echo.md"),
                "[NAME]: echo\n[DESCRIPTION]: Echoes.\n[PERMISSION]: example.echo\n[SCHEMA]:\n{}");
        Files.writeString(folder.resolve("echo.sh"), "echo \"got $(cat)\"\n");
        Files.writeString(folder.resolve("broken.md"), "[NAME]: broken\n");
        Files.writeString(folder.resolve("broken.sh"), "");
        load();
        assertEquals(1, this.registry.all().size());
        AgentTool echo = this.registry.find("echo").orElseThrow();
        assertEquals("example.echo", echo.getPermission());
        assertEquals("got {\"a\":\"b\"}", echo.execute(Map.of("a", "b"), ToolCaller.SERVER).join());
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    @Timeout(20)
    void aScriptThatNeverEndsIsStoppedWithItsChildren() throws IOException {
        Path script = this.data.resolve("slow.sh");
        Files.writeString(script, "sleep 300\n");
        ScriptDefinition definition = ScriptDefinition.parse("[NAME]: slow\n[DESCRIPTION]: Slow.\n[SCHEMA]:\n{}").orElseThrow();
        assertEquals("Error: The script did not finish within 1 seconds and was stopped.",
                new ScriptTool(definition, script.toFile(), Duration.ofSeconds(1)).execute(Map.of(), ToolCaller.SERVER).join());
    }
}
