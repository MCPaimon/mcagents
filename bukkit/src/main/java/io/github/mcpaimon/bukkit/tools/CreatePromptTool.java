package io.github.mcpaimon.bukkit.tools;

import io.github.mcpaimon.api.model.AIAccount;
import io.github.mcpaimon.common.MCAgentsProvider;
import io.github.mcpaimon.tools.AITool;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Tool for creating a new reusable prompt in {@code prompts.json} (Requires OP).
 * The prompt may optionally be limited to a set of tools, which restricts the
 * AI to exactly those tools when the prompt runs via {@code /ai prompt <id>}.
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
        return "Creates and saves a new reusable prompt into prompts.json, optionally limited to specific tools. Existing prompt ids are never overwritten. Requires OP.";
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
        // Permission Check: console or online OP players only (fails closed)
        Optional<String> denied = ToolPermissions.requireOp(account, "create new prompts");
        if (denied.isPresent()) {
            return CompletableFuture.completedFuture(denied.get());
        }

        String id = asString(arguments.get("id"));
        String prompt = asString(arguments.get("prompt"));
        String toolsRaw = asString(arguments.get("tools"));

        if (id == null || id.isBlank()) {
            return CompletableFuture.completedFuture("Error: Missing 'id'.");
        }
        if (prompt == null || prompt.isBlank()) {
            return CompletableFuture.completedFuture("Error: Missing 'prompt'.");
        }

        List<String> tools = parseTools(toolsRaw);

        // Warn about tool names that are not registered so typos are caught early,
        // but still allow them: the tools may be registered later by an extension.
        List<String> unknown = new ArrayList<>();
        for (String tool : tools) {
            if (provider.getRegisteredTool(tool) == null) {
                unknown.add(tool);
            }
        }

        boolean added = provider.registerPrompt(id, prompt, tools);
        if (!added) {
            return CompletableFuture.completedFuture("Error: Prompt '" + id + "' already exists; nothing was changed.");
        }

        String result = "Success: Prompt '" + id + "' saved to prompts.json"
                + (tools.isEmpty() ? " (full workflow)." : " limited to tools: " + String.join(", ", tools) + ".");
        if (!unknown.isEmpty()) {
            result += " Warning: these tools are not currently registered: " + String.join(", ", unknown) + ".";
        }
        return CompletableFuture.completedFuture(result);
    }

    private static String asString(Object value) {
        return value == null ? null : value.toString();
    }

    /** Splits a comma-separated tool list into trimmed, non-empty tool names. */
    private static List<String> parseTools(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> tools = new ArrayList<>(Arrays.asList(raw.split(",")));
        tools.replaceAll(String::trim);
        tools.removeIf(String::isBlank);
        return tools;
    }
}
