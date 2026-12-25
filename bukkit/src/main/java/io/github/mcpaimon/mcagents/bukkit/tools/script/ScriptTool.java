package io.github.mcpaimon.mcagents.bukkit.tools.script;

import com.google.gson.Gson;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * A tool that runs a script. The script reads the AI's arguments as JSON from
 * its standard input, never from the command line, where a Windows shell would
 * run a part of them. What it prints is the result.
 */
final class ScriptTool implements AgentTool {

    private static final Gson GSON = new Gson();
    private static final Executor WORKERS = Executors.newVirtualThreadPerTaskExecutor();
    private static final int MAX_OUTPUT_BYTES = 64 * 1024;

    private final ScriptDefinition definition;
    private final File script;
    private final Duration limit;

    ScriptTool(ScriptDefinition definition, File script, Duration limit) {
        this.definition = definition;
        this.script = script;
        this.limit = limit;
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
        return CompletableFuture.supplyAsync(() -> run(GSON.toJson(arguments)), WORKERS);
    }

    private String run(String arguments) {
        Process process;
        try {
            process = new ProcessBuilder(command())
                    .directory(this.script.getParentFile())
                    // One stream, so a long error output cannot fill a pipe nobody reads.
                    .redirectErrorStream(true)
                    .start();
        } catch (IOException e) {
            return "Failed to execute external script tool: " + e.getMessage();
        }
        CompletableFuture<String> output = CompletableFuture.supplyAsync(() -> read(process), WORKERS);
        try (OutputStream input = process.getOutputStream()) {
            input.write(arguments.getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // A script that needs no arguments may end without reading them.
        }
        try {
            return output.get(this.limit.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
            return "Error: The script did not finish within " + this.limit.toSeconds() + " seconds and was stopped.";
        } catch (ExecutionException e) {
            return "Failed to execute external script tool: " + e.getCause().getMessage();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Execution Interrupted: " + e.getMessage();
        }
    }

    /** Reads until the script ends, and drops what is too long for the AI. */
    private static String read(Process process) {
        try (InputStream printed = process.getInputStream()) {
            String text = new String(printed.readNBytes(MAX_OUTPUT_BYTES), StandardCharsets.UTF_8).trim();
            printed.transferTo(OutputStream.nullOutputStream());
            return text;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private List<String> command() {
        String path = this.script.getAbsolutePath();
        if (path.endsWith(".py")) {
            return List.of(ScriptFolder.isWindows() ? "python" : "python3", path);
        }
        return path.endsWith(".bat") ? List.of("cmd.exe", "/c", path) : List.of("bash", path);
    }
}
