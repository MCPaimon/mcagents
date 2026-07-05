package io.github.mcpaimon.bukkit.tools;

import io.github.mcpaimon.api.model.AIAccount;
import io.github.mcpaimon.api.model.AIActiveSession;
import io.github.mcpaimon.api.model.AIPlatform;
import io.github.mcpaimon.common.MCAgentsProvider;
import io.github.mcpaimon.tools.AITool;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Tool for creating a new reusable prompt. When invoked from the console the prompt is
 * saved into {@code prompts.json} (the console-only server registry); when invoked by a
 * player it is saved as a personal prompt owned by that player in the database. The
 * prompt may optionally be limited to a set of tools, which restricts the AI to exactly
 * those tools when the prompt runs via {@code /ai prompt <id>}.
 *
 * <p>After a successful save, registered tools that might fit the new prompt are looked
 * up with a single, cheap AI call (only tool names and descriptions are sent) and
 * returned to the owner as one batched suggestion. Suggested tools are never added
 * automatically: the owner must confirm first, after which the AI applies them with the
 * {@code add_prompt_tools} tool.</p>
 */
public class CreatePromptTool implements AITool {

    private final MCAgentsProvider provider;

    /**
     * Workflow client used for the single tool suggestion call after a save;
     * {@code null} disables suggestions.
     */
    private final MCAgentsProvider.IAIWorkflowClient aiClient;

    public CreatePromptTool(MCAgentsProvider provider, MCAgentsProvider.IAIWorkflowClient aiClient) {
        this.provider = provider;
        this.aiClient = aiClient;
    }

    @Override
    public String getName() {
        return "create_prompt";
    }

    @Override
    public String getDescription() {
        return "Creates and saves a new reusable prompt, optionally limited to specific tools. The console saves server prompts into prompts.json; players save personal prompts into the database. Existing prompt ids are never overwritten. The result may include a batched suggestion of fitting tools; they are not added automatically and require the owner's confirmation.";
    }

    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"id\": { \"type\": \"string\", \"description\": \"Unique id for the prompt (e.g. my_weather_check)\" },"
                + "    \"prompt\": { \"type\": \"string\", \"description\": \"The prompt text to store\" },"
                + "    \"tools\": { \"type\": \"string\", \"description\": \"Optional comma-separated tool names the prompt is limited to; leave empty for the full workflow\" }"
                + "  },"
                + "  \"required\": [\"id\", \"prompt\"]"
                + "}";
    }

    @Override
    public List<String> getCategories() {
        return List.of("system_management", "admin");
    }

    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, AIAccount account) {
        String id = asString(arguments.get("id"));
        String prompt = asString(arguments.get("prompt"));
        String toolsRaw = asString(arguments.get("tools"));

        if (id == null || id.isBlank()) {
            return CompletableFuture.completedFuture("Error: Missing 'id'.");
        }
        if (prompt == null || prompt.isBlank()) {
            return CompletableFuture.completedFuture("Error: Missing 'prompt'.");
        }

        List<String> tools = MCAgentsProvider.parseToolList(toolsRaw);

        // Warn about tool names that are not registered so typos are caught early,
        // but still allow them: the tools may be registered later by an extension.
        List<String> unknown = new ArrayList<>();
        for (String tool : tools) {
            if (provider.getRegisteredTool(tool) == null) {
                unknown.add(tool);
            }
        }
        String warning = unknown.isEmpty()
                ? ""
                : " Warning: these tools are not currently registered: " + String.join(", ", unknown) + ".";
        String toolsSummary = tools.isEmpty()
                ? " (full workflow)."
                : " limited to tools: " + String.join(", ", tools) + ".";

        if (ToolPermissions.isConsole(account)) {
            // Console: persist into the console-only prompts.json registry.
            boolean added = provider.registerPrompt(id, prompt, tools);
            if (!added) {
                return CompletableFuture.completedFuture("Error: Prompt '" + id + "' already exists; nothing was changed.");
            }
            return appendSuggestions(
                    "Success: Prompt '" + id + "' saved to prompts.json" + toolsSummary + warning,
                    id, prompt, tools, account);
        }

        // Player: save a personal prompt owned by the calling account in the database.
        final String toolsValue = String.join(", ", tools);
        return provider.getAccountPrompt(account.accountType(), account.accountUuid(), id).thenCompose(existing -> {
            if (existing.isPresent()) {
                return CompletableFuture.completedFuture(
                        "Error: You already have a prompt named '" + id + "'; nothing was changed.");
            }
            return provider.createAccountPrompt(account.accountType(), account.accountUuid(), id, prompt, toolsValue)
                    .thenCompose(saved -> appendSuggestions(
                            "Success: Personal prompt '" + id + "' saved" + toolsSummary
                                    + " Run it with /ai prompt " + id + "." + warning,
                            id, prompt, tools, account));
        });
    }

    /**
     * Looks for registered tools that might fit the freshly saved prompt and appends
     * them to the save result as one batched suggestion. A single AI call is used and
     * it sends only the candidate tool names and descriptions (never their schemas),
     * so the whole suggestion costs one cheap request regardless of how many tools
     * match. Suggestions are best effort: any failure returns the plain save result.
     *
     * @param saved       The successful save message to append to.
     * @param id          The saved prompt id.
     * @param prompt      The saved prompt text the candidates are matched against.
     * @param chosenTools The tools the owner already put on the prompt.
     * @param account     The account that saved the prompt.
     * @return The save message, with the batched suggestion when any tool fits.
     */
    private CompletableFuture<String> appendSuggestions(String saved, String id, String prompt, List<String> chosenTools, AIAccount account) {
        if (aiClient == null) {
            return CompletableFuture.completedFuture(saved);
        }
        List<AITool> candidates = new ArrayList<>();
        for (AITool tool : provider.getAllRegisteredTools()) {
            if (!chosenTools.contains(tool.getName())) {
                candidates.add(tool);
            }
        }
        if (candidates.isEmpty()) {
            return CompletableFuture.completedFuture(saved);
        }

        return provider.getActiveSession(account.accountType(), account.accountUuid()).thenCompose(sessionOpt -> {
            if (sessionOpt.isEmpty()) {
                return CompletableFuture.completedFuture(saved);
            }
            AIActiveSession session = sessionOpt.get();
            return provider.getPlatforms().thenCompose(platforms -> {
                AIPlatform platform = platforms.stream()
                        .filter(p -> p.id() == session.platformId())
                        .findFirst()
                        .orElse(null);
                if (platform == null) {
                    return CompletableFuture.completedFuture(saved);
                }
                return aiClient.selectTools(platform, session.modelId(), account, prompt, candidates).thenApply(result -> {
                    List<String> names = result.data();
                    if (names == null || names.isEmpty()) {
                        return saved;
                    }
                    List<String> suggested = new ArrayList<>();
                    for (AITool candidate : candidates) {
                        if (names.contains(candidate.getName())) {
                            suggested.add(candidate.getName());
                        }
                    }
                    if (suggested.isEmpty()) {
                        return saved;
                    }
                    return saved + " Suggestion: these registered tools might fit this prompt: "
                            + String.join(", ", suggested)
                            + ". They were NOT added. Ask the owner whether to add any of them, and only call add_prompt_tools for prompt '"
                            + id + "' after the owner confirms; do not add them on your own.";
                });
            });
        }).exceptionally(e -> saved);
    }

    private static String asString(Object value) {
        return value == null ? null : value.toString();
    }
}
