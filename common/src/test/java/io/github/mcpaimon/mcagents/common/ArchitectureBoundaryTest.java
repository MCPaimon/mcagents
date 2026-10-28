package io.github.mcpaimon.mcagents.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards {@link MCAgentsProvider} against being bypassed.
 *
 * <p>The provider is the single source of truth for everything the platform
 * layer may reach: storage and the AI workflow alike. Java cannot express
 * "public within this Gradle project", so the boundary is enforced here
 * instead — this test reads the {@code bukkit} and {@code platforms:*} sources
 * and fails the build when one of them names a storage backend, the
 * persistence contract, or the workflow client.</p>
 *
 * <p>When this test fails, the fix is to add what the caller needs to
 * {@link MCAgentsProvider}, not to relax the rule.</p>
 */
class ArchitectureBoundaryTest {

    /**
     * Source roots that must go through the provider, relative to this module.
     *
     * <p>A root that does not exist is skipped, so the list can name a module
     * before it is added.</p>
     */
    private static final String[] PLATFORM_SOURCE_ROOTS = {
        "../bukkit/src/main/java",
        "../platforms/spigotmc/src/main/java",
        "../platforms/papermc/src/main/java",
        "../platforms/foliamc/src/main/java",
        "../platforms/engine/src/main/java"
    };

    /**
     * Identifiers no platform source may mention: the persistence contract, the
     * concrete backends, the workflow client, the pieces the provider is built
     * from, and the packages they live in.
     */
    private static final Pattern FORBIDDEN = Pattern.compile(
        "\\b(IAIDatabase|MCAgentsSQLite|MCAgentsMySQL|MCAgentsPostgreSQL|MCAgentsMongoDB|MCAgentsAPI|MCAgentsAPIClient|DatabaseFactory"
            + "|AIWorkflowEngine|TokenCipher|ToolRegistry|CategoryRegistry|PromptRegistry"
            + "|PlatformResolver|AccountManager|ApiKeyResolver|ToolListParser|ConversationComposer"
            + "|PromptDispatcher|ModelCatalog|AccountPromptStore|GlobalAgent)\\b"
            + "|io\\.github\\.mcpaimon\\.mcagents\\.common\\.(database|central|client|utils)\\b");

    /**
     * Fails with every offending file and line when a platform source names one
     * of the internals the provider exists to hide.
     *
     * @throws IOException When a source root cannot be walked.
     */
    @Test
    @DisplayName("Platform modules reach storage and the AI only through MCAgentsProvider")
    void platformModulesDoNotTouchProviderInternals() throws IOException {
        List<String> violations = new ArrayList<>();

        for (String root : PLATFORM_SOURCE_ROOTS) {
            Path sourceRoot = Path.of(root);
            if (!Files.isDirectory(sourceRoot)) {
                // The module layout changed; that is a separate problem from
                // this rule, so skip rather than fail on a missing directory.
                continue;
            }
            try (Stream<Path> files = Files.walk(sourceRoot)) {
                files.filter(path -> path.toString().endsWith(".java")).forEach(path -> {
                    List<String> lines;
                    try {
                        lines = Files.readAllLines(path);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    for (int index = 0; index < lines.size(); index++) {
                        String line = lines.get(index);
                        // A mention inside a comment is documentation, not a
                        // dependency, so only real code counts.
                        if (FORBIDDEN.matcher(stripComment(line)).find()) {
                            violations.add(path + ":" + (index + 1) + "  " + line.trim());
                        }
                    }
                });
            }
        }

        assertTrue(violations.isEmpty(),
            "Platform code must go through MCAgentsProvider instead of naming its internals:\n"
                + String.join("\n", violations));
    }

    /**
     * Removes trailing line comments and whole-line block comment bodies, so
     * prose mentioning a backend by name does not count as a dependency.
     *
     * @param line The source line.
     * @return The code portion of the line, empty when the line is all comment.
     */
    private static String stripComment(String line) {
        String trimmed = line.trim();
        if (trimmed.startsWith("//") || trimmed.startsWith("*") || trimmed.startsWith("/*")) {
            return "";
        }
        int comment = line.indexOf("//");
        return comment >= 0 ? line.substring(0, comment) : line;
    }
}
