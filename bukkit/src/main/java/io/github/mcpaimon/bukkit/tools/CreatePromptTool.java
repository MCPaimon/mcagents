package io.github.mcpaimon.bukkit.tools;

import io.github.mcpaimon.api.model.AIAccount;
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
 */
public class CreatePromptTool implements AITool {

    private final MCAgentsProvider provider;

    public CreatePromptTool(MCAgentsProvider provider) {
        this.provider = provider;
    }

    @Override
    public String getName() {
        return "create_prompt";
    }

    @Override
    public String getDescription() {
        return "Creates and saves a new reusable prompt, optionally limited to specific tools. The console saves server prompts into prompts.json; players save personal prompts into the database. Existing prompt ids are never overwritten.";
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
            return CompletableFuture.completedFuture(
                    "Success: Prompt '" + id + "' saved to prompts.json" + toolsSummary + warning);
        }

        // Player: save a personal prompt owned by the calling account in the database.
        final String toolsValue = String.join(", ", tools);
        return provider.getAccountPrompt(account.accountType(), account.accountUuid(), id).thenCompose(existing -> {
            if (existing.isPresent()) {
                return CompletableFuture.completedFuture(
                        "Error: You already have a prompt named '" + id + "'; nothing was changed.");
            }
            return provider.createAccountPrompt(account.accountType(), account.accountUuid(), id, prompt, toolsValue)
                    .thenApply(saved -> "Success: Personal prompt '" + id + "' saved" + toolsSummary
                            + " Run it with /ai prompt " + id + "." + warning);
        });
    }

    private static String asString(Object value) {
        return value == null ? null : value.toString();
    }
}
