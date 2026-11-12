package io.github.mcpaimon.mcagents.bukkit.tools;

import com.google.gson.Gson;
import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.tools.ToolAccess;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Dynamically executes external scripts (.py, .sh, .bat) as AI tools.
 */
public class ScriptAITool implements AITool {

    /**
     * The JSON codec used to hand the AI's arguments to the script.
     */
    private static final Gson GSON = new Gson();

    /**
     * The tool name the AI calls this script by.
     */
    private final String name;
    /**
     * The description the AI decides from.
     */
    private final String description;
    /**
     * The JSON schema of the arguments the script accepts.
     */
    private final String schema;
    /**
     * The categories this tool is offered under.
     */
    private final List<String> categories;
    /**
     * The script executed when the tool runs.
     */
    private final File scriptFile;
    /**
     * The node that grants this tool, or null for the derived default.
     */
    private final String permission;

    /**
     * Constructs a tool backed by an external script.
     *
     * @param name        The tool name the AI calls it by.
     * @param description The description the AI decides from.
     * @param schema      The JSON schema of the script's arguments.
     * @param categories  The categories the tool is offered under.
     * @param scriptFile  The script to execute.
     */
    public ScriptAITool(String name, String description, String schema, List<String> categories, File scriptFile) {
        this(name, description, schema, categories, scriptFile, null);
    }

    /**
     * Constructs a tool backed by an external script and gated by a node.
     *
     * @param name        The tool name the AI calls it by.
     * @param description The description the AI decides from.
     * @param schema      The JSON schema of the script's arguments.
     * @param categories  The categories the tool is offered under.
     * @param scriptFile  The script to execute.
     * @param permission  The node that grants the tool; blank or null uses
     *                    {@code mcpaimon.mcagents.tool.<name>}.
     */
    public ScriptAITool(String name, String description, String schema, List<String> categories, File scriptFile,
                        String permission) {
        this.name = name;
        this.description = description;
        this.schema = schema;
        this.categories = categories;
        this.scriptFile = scriptFile;
        this.permission = (permission == null || permission.isBlank()) ? null : permission.trim();
    }

    /** {@inheritDoc} */
    @Override
    public String getPermission() {
        return permission != null ? permission : ToolAccess.defaultPermission(name);
    }

    /** {@inheritDoc} */
    @Override
    public String getName() {
        return name;
    }

    /** {@inheritDoc} */
    @Override
    public String getDescription() {
        return description;
    }

    /** {@inheritDoc} */
    @Override
    public String getParametersJsonSchema() {
        return schema;
    }

    /** {@inheritDoc} */
    @Override
    public List<String> getCategories() {
        return categories;
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, AIAccount account) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                String argJson = GSON.toJson(arguments);
                boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");

                // Fix for Windows command-line parser stripping double quotes from JSON arguments
                if (isWindows) {
                    argJson = argJson.replace("\"", "\\\"");
                }

                ProcessBuilder pb;

                // Determine execution command based on file extension
                if (scriptFile.getName().endsWith(".py")) {
                    String pythonCmd = isWindows ? "python" : "python3";
                    pb = new ProcessBuilder(pythonCmd, scriptFile.getAbsolutePath(), argJson);
                } else if (scriptFile.getName().endsWith(".sh")) {
                    pb = new ProcessBuilder("bash", scriptFile.getAbsolutePath(), argJson);
                } else if (scriptFile.getName().endsWith(".bat")) {
                    pb = new ProcessBuilder("cmd.exe", "/c", scriptFile.getAbsolutePath(), argJson);
                } else {
                    return "Error: Unsupported script type for file " + scriptFile.getName();
                }

                pb.directory(scriptFile.getParentFile());
                pb.redirectErrorStream(true); // Redirect stderr to stdout to prevent deadlock on large error outputs

                Process process = pb.start();

                // Read merged standard output and error stream
                String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();

                process.waitFor();

                return output;

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return "Execution Interrupted: " + e.getMessage();
            } catch (Exception e) {
                return "Failed to execute external script tool: " + e.getMessage();
            }
        });
    }
}
