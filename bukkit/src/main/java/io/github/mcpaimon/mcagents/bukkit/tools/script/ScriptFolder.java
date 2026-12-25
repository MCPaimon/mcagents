package io.github.mcpaimon.mcagents.bukkit.tools.script;

import io.github.mcengine.mclibs.api.agent.AgentTool;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.logging.Logger;
import java.util.stream.Stream;

/** The folder of script tools: a definition in Markdown beside a script of the same name. */
public final class ScriptFolder {

    private static final List<String> EXAMPLES = List.of("README.md", "climate/get_weather.md", "climate/get_weather.py",
            "time/get_local_time.md");

    /** How long a script may run. */
    private static final Duration SCRIPT_LIMIT = Duration.ofSeconds(30);

    private final File folder;
    private final Logger logger;

    /**
     * Points at the folder.
     *
     * @param folder The folder.
     * @param logger Where problems are reported.
     */
    public ScriptFolder(File folder, Logger logger) {
        this.folder = folder;
        this.logger = logger;
    }

    /**
     * Registers every tool in the folder and its subfolders. A missing or empty
     * folder gets examples first.
     *
     * @param registry Where the tools go.
     */
    public void registerInto(Consumer<AgentTool> registry) {
        String[] present = this.folder.list();
        if (present == null || present.length == 0) {
            writeExamples();
        }
        try (Stream<Path> files = Files.walk(this.folder.toPath())) {
            files.map(Path::toFile)
                    .filter(file -> file.getName().endsWith(".md") && !file.getName().equalsIgnoreCase("README.md"))
                    .forEach(file -> register(file, registry));
        } catch (IOException e) {
            this.logger.warning("Failed to read the custom tools folder: " + e.getMessage());
        }
    }

    static boolean isWindows() {
        return System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
    }

    private void register(File markdown, Consumer<AgentTool> registry) {
        String baseName = markdown.getName().substring(0, markdown.getName().length() - ".md".length());
        Optional<File> script = Stream.of(".py", ".bat", ".sh")
                .map(extension -> new File(markdown.getParentFile(), baseName + extension)).filter(File::exists).findFirst();
        if (script.isEmpty()) {
            this.logger.warning("No executable script (.py, .sh, .bat) found for tool definition: " + markdown.getName());
            return;
        }
        try {
            Optional<ScriptDefinition> definition = ScriptDefinition.parse(Files.readString(markdown.toPath()));
            if (definition.isEmpty()) {
                this.logger.warning("Failed to parse required metadata ([NAME], [DESCRIPTION], [SCHEMA]) from " + markdown.getName());
                return;
            }
            registry.accept(new ScriptTool(definition.get(), script.get(), SCRIPT_LIMIT));
            this.logger.info("Successfully loaded custom tool: " + definition.get().name() + " -> [" + script.get().getName() + "]");
        } catch (IOException e) {
            this.logger.severe("Error reading markdown tool definition " + markdown.getName() + ": " + e.getMessage());
        }
    }

    private void writeExamples() {
        this.logger.info("Custom tools directory is empty or not found. Creating default examples...");
        String clock = isWindows() ? "time/get_local_time.bat" : "time/get_local_time.sh";
        for (String example : Stream.concat(EXAMPLES.stream(), Stream.of(clock)).toList()) {
            File file = new File(this.folder, example);
            try (InputStream content = ScriptFolder.class.getResourceAsStream("/examples/" + example)) {
                Files.createDirectories(file.getParentFile().toPath());
                Files.copy(content, file.toPath());
            } catch (IOException e) {
                this.logger.warning("Failed to create the example " + example + ": " + e.getMessage());
            }
        }
    }
}
