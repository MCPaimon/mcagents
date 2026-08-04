package io.github.mcpaimon.mcagents.bukkit.command.utils;

import io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand;
import io.github.mcpaimon.mcagents.bukkit.manager.TesterManager;
import io.github.mcpaimon.mcagents.bukkit.manager.TesterManager.TesterEntry;
import io.github.mcpaimon.mcagents.bukkit.util.AIErrors;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.tools.AITool;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Runs the automated AI test suite declared in {@code tester.json} and writes a Markdown report per
 * test. Tests are executed against the dedicated {@code tester} account configured under the
 * {@code tester} section of {@code config.yml} (its own platform, model, and token), independent of
 * any player or the console.
 *
 * <p>Usage:</p>
 * <ul>
 *   <li>{@code /ai tester <plugin>} — run every test registered for the plugin.</li>
 *   <li>{@code /ai tester <plugin> <id>} — run only the named test.</li>
 * </ul>
 *
 * <p>Reports are saved to
 * {@code plugins/MCAgents/tester/<plugin>/<yyyy-MM-dd_HH-mm-ss>/<id>.md}.</p>
 */
public class HandleTester {

    /** File-system-safe timestamp for the per-run report directory. */
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    /**
     * Prevents instantiation: this class is a holder of a static subcommand handler.
     */
    private HandleTester() {
    }

    /**
     * Entry point for {@code /ai tester}. Restricted to operators and the console because it spends
     * the tester token and writes files to disk.
     *
     * @param command The main command instance, exposing the provider, config, and tester registry.
     * @param sender  The command sender.
     * @param type    The resolved account type (unused; tests always run as the tester account).
     * @param uuid    The resolved account UUID (unused; tests always run as the tester account).
     * @param args    The command arguments: {@code args[1]} is the plugin, optional {@code args[2]} the id.
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender, String type, String uuid, String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: You do not have permission to use this command.");
            return;
        }

        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /ai tester <plugin> [test_id]");
            List<String> plugins = new ArrayList<>(command.getTesterManager().getPluginNames());
            if (!plugins.isEmpty()) {
                sender.sendMessage(ChatColor.GRAY + "[MCAgents] Registered plugins: " + String.join(", ", plugins));
            }
            return;
        }

        String pluginName = args[1];
        TesterManager tester = command.getTesterManager();
        Map<String, TesterEntry> pluginTests = tester.getPluginTests(pluginName);
        if (pluginTests == null || pluginTests.isEmpty()) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] No tests registered for plugin '" + pluginName + "' in tester.json.");
            List<String> plugins = new ArrayList<>(tester.getPluginNames());
            if (!plugins.isEmpty()) {
                sender.sendMessage(ChatColor.GRAY + "[MCAgents] Registered plugins: " + String.join(", ", plugins));
            }
            return;
        }

        // Select the tests to run: a single named test, or every test for the plugin.
        List<TesterEntry> entries = new ArrayList<>();
        if (args.length >= 3) {
            String testId = args[2];
            TesterEntry entry = pluginTests.get(testId);
            if (entry == null) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] No test '" + testId + "' for plugin '" + pluginName + "'.");
                sender.sendMessage(ChatColor.GRAY + "[MCAgents] Available tests: " + String.join(", ", pluginTests.keySet()));
                return;
            }
            entries.add(entry);
        } else {
            entries.addAll(pluginTests.values());
        }

        // Resolve the tester account settings from config.yml.
        String testerPlatform = command.getPlugin().getConfig().getString("tester.platform");
        String testerModel = command.getPlugin().getConfig().getString("tester.model");
        String testerToken = command.getPlugin().getConfig().getString("tester.token");
        if (isBlank(testerPlatform) || isBlank(testerModel) || isBlank(testerToken)) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] The 'tester' section in config.yml is incomplete. Set tester.platform, tester.model, and tester.token.");
            return;
        }

        File runDir = new File(command.getPlugin().getDataFolder(),
                "tester" + File.separator + sanitize(pluginName) + File.separator + TIMESTAMP.format(LocalDateTime.now()));

        sender.sendMessage(ChatColor.GREEN + "[MCAgents] Running " + entries.size() + " test(s) for '" + pluginName + "'");
        sender.sendMessage(ChatColor.GREEN + "[MCAgents] Platform: " + ChatColor.WHITE + testerPlatform);
        sender.sendMessage(ChatColor.GREEN + "[MCAgents] Model: " + ChatColor.WHITE + testerModel);

        MCAgentsProvider provider = command.getProvider();
        provider.getPlatforms().thenCompose(platforms -> {
            Integer platformId = platforms.stream()
                    .filter(p -> p.displayName().equalsIgnoreCase(testerPlatform))
                    .map(io.github.mcpaimon.mcagents.api.model.AIPlatform::id)
                    .findFirst()
                    .orElse(null);
            if (platformId == null) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Tester platform '" + testerPlatform
                        + "' is not registered. Add it under 'platforms' in config.yml.");
                return CompletableFuture.completedFuture(null);
            }

            // Provision the dedicated tester account with the configured token, then run the suite.
            final int resolvedPlatformId = platformId;
            return provider.setupAccount("tester", MCAgentsCommand.TESTER_UUID.toString(), resolvedPlatformId, testerToken)
                    .thenCompose(account -> runAll(command, sender, resolvedPlatformId, testerModel, entries, runDir))
                    .thenRun(() -> sender.sendMessage(ChatColor.GREEN + "[MCAgents] Testing complete. Reports saved under "
                            + "plugins/MCAgents/tester/" + sanitize(pluginName) + "/" + runDir.getName() + "/"));
        }).exceptionally(throwable -> {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Tester error: " + AIErrors.rootMessage(throwable));
            return null;
        });
    }

    /**
     * Runs the given tests one after another so their console output and API calls stay ordered.
     */
    private static CompletableFuture<Void> runAll(MCAgentsCommand command, CommandSender sender, int platformId,
                                                  String model, List<TesterEntry> entries, File runDir) {
        CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
        for (TesterEntry entry : entries) {
            chain = chain.thenCompose(ignored -> runOne(command, sender, platformId, model, entry, runDir));
        }
        return chain;
    }

    /**
     * Executes one test: sends the prompt (limited to its tools), asks the AI for a short evaluation
     * summary, and writes the Markdown report. Failures are captured into the report rather than
     * aborting the run.
     */
    private static CompletableFuture<Void> runOne(MCAgentsCommand command, CommandSender sender, int platformId,
                                                  String model, TesterEntry entry, File runDir) {
        String promptText = entry.prompt();
        sender.sendMessage(ChatColor.GRAY + "[MCAgents] Testing '" + entry.id() + "'...");

        MCAgentsProvider provider = command.getProvider();
        List<AITool> tools = HandleAsk.resolveTools(provider, entry.tools());
        String testerUuid = MCAgentsCommand.TESTER_UUID.toString();

        CompletableFuture<MCAgentsProvider.AIResponse> resultFuture = tools.isEmpty()
                ? provider.sendPrompt("tester", testerUuid, platformId, model, promptText)
                : provider.sendPromptWithTools("tester", testerUuid, platformId, model, promptText, tools);

        return resultFuture.thenCompose(result -> {
            String resultText = result.content();
            // A second, tool-free call asks the model to evaluate its own test output.
            String summaryPrompt = buildSummaryPrompt(promptText, resultText);
            return provider.sendPromptWithTools("tester", testerUuid, platformId, model, summaryPrompt, List.of())
                    .<Void>handle((summaryResponse, throwable) -> {
                        String summaryText = (throwable != null || summaryResponse == null)
                                ? "Summary generation failed: " + (throwable != null ? AIErrors.rootMessage(throwable) : "no response")
                                : summaryResponse.content();
                        writeReport(command, sender, runDir, entry, promptText, resultText, summaryText);
                        return null;
                    });
        }).exceptionally(throwable -> {
            // The test call itself failed: still record a report documenting the failure.
            String resultText = "Test execution failed: " + AIErrors.rootMessage(throwable);
            writeReport(command, sender, runDir, entry, promptText, resultText, "Test did not complete; see result above.");
            return null;
        });
    }

    /**
     * Builds the meta-prompt that asks the AI to judge a single test's outcome.
     */
    private static String buildSummaryPrompt(String promptText, String resultText) {
        return "You are a QA reviewer for an automated Minecraft AI plugin test. Given the test prompt and the "
                + "AI's result below, reply with a concise 2-4 sentence summary stating whether the AI handled the "
                + "test correctly and note any errors, missing tool usage, or unexpected output.\n\n"
                + "Test prompt:\n" + promptText + "\n\nAI result:\n" + resultText;
    }

    /**
     * Writes one test report to {@code <runDir>/<id>.md} using the required
     * {@code prompt / result / summary} layout, reporting a write failure to the sender.
     */
    private static void writeReport(MCAgentsCommand command, CommandSender sender, File runDir, TesterEntry entry,
                                    String promptText, String resultText, String summaryText) {
        String markdown = "prompt:\n" + promptText + "\n\n"
                + "result:\n" + resultText + "\n\n"
                + "summary:\n" + summaryText + "\n";
        File reportFile = new File(runDir, sanitize(entry.id()) + ".md");
        try {
            if (!runDir.exists()) {
                runDir.mkdirs();
            }
            Files.writeString(reportFile.toPath(), markdown, StandardCharsets.UTF_8);
            sender.sendMessage(ChatColor.AQUA + "[MCAgents] Saved report for '" + entry.id() + "'.");
        } catch (Exception e) {
            command.getPlugin().getLogger().warning("Failed to write tester report " + reportFile.getPath() + ": " + e.getMessage());
            sender.sendMessage(ChatColor.RED + "[MCAgents] Failed to save report for '" + entry.id() + "': " + e.getMessage());
        }
    }

    /**
     * Replaces characters unsafe for a file or directory name with an underscore.
     */
    private static String sanitize(String name) {
        return name == null ? "unnamed" : name.replaceAll("[^A-Za-z0-9_.-]", "_");
    }

    /**
     * Reports whether a configured value is missing or empty.
     *
     * @param value The value to check.
     * @return True when the value is null or contains only whitespace.
     */
    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
