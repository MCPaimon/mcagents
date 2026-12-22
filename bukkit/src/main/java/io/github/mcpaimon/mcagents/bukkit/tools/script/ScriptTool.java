package io.github.mcpaimon.mcagents.bukkit.tools.script;

import com.google.gson.Gson;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * A tool that runs a script. The script gets the AI's arguments as one JSON
 * string, and what it prints is the result.
 */
final class ScriptTool implements AgentTool {

    private static final Gson GSON = new Gson();

    private final ScriptDefinition definition;
    private final File script;

    ScriptTool(ScriptDefinition definition, File script) {
        this.definition = definition;
        this.script = script;
    }

    @Override
    public String getName() {
        return this.definition.name();
    }

    @Override
    public String getDescription() {
        return this.definition.description();
    }

    @Override
    public String getParametersJsonSchema() {
        return this.definition.schema();
    }

    @Override
    public List<String> getCategories() {
        return this.definition.categories();
    }

    @Override
    public String getPermission() {
        return this.definition.permission();
    }

    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
        return CompletableFuture.supplyAsync(() -> run(GSON.toJson(arguments)));
    }

    private String run(String arguments) {
        try {
            Process process = new ProcessBuilder(command(arguments))
                    .directory(this.script.getParentFile())
                    // One stream, so a long error output cannot fill a pipe nobody reads.
                    .redirectErrorStream(true)
                    .start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            process.waitFor();
            return output;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Execution Interrupted: " + e.getMessage();
        } catch (IOException e) {
            return "Failed to execute external script tool: " + e.getMessage();
        }
    }

    private List<String> command(String arguments) {
        boolean windows = ScriptFolder.isWindows();
        // The Windows command line drops the double quotes JSON needs.
        String json = windows ? arguments.replace("\"", "\\\"") : arguments;
        String path = this.script.getAbsolutePath();
        if (path.endsWith(".py")) {
            return List.of(windows ? "python" : "python3", path, json);
        }
        return path.endsWith(".bat") ? List.of("cmd.exe", "/c", path, json) : List.of("bash", path, json);
    }
}
