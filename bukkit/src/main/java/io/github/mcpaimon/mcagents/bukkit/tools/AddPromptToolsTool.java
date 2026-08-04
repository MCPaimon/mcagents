package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.PromptEntry;
import io.github.mcpaimon.mcagents.tools.AITool;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Tool for adding tools to an existing reusable prompt after its owner confirmed a
 * suggestion (see {@link CreatePromptTool}). The console updates the {@code prompts.json}
 * registry; players update the personal prompt owned by their account in the database.
 * Tools are only ever added, never removed, and duplicates are skipped.
 */
public class AddPromptToolsTool implements AITool {

    /**
     * The provider this tool updates the prompt through.
     */
    private final MCAgentsProvider provider;

    /**
     * Constructs the tool.
     *
     * @param provider The provider the tool updates the prompt through.
     */
    public AddPromptToolsTool(MCAgentsProvider provider) {
        this.provider = provider;
    }

    /** {@inheritDoc} */
    @Override
    public String getName() {
        return "add_prompt_tools";
    }

    /** {@inheritDoc} */
    @Override
    public String getDescription() {
        return "Adds tools to an existing reusable prompt. Only call this after the prompt owner has explicitly confirmed which suggested tools to add; never add tools the owner has not agreed to. The console updates prompts.json; players update their own personal prompt.";
    }

    /** {@inheritDoc} */
    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"id\": { \"type\": \"string\", \"description\": \"Id of the existing prompt to add tools to\" },"
                + "    \"tools\": { \"type\": \"string\", \"description\": \"Comma-separated tool names the owner confirmed to add\" }"
                + "  },"
                + "  \"required\": [\"id\", \"tools\"]"
                + "}";
    }

    /** {@inheritDoc} */
    @Override
    public List<String> getCategories() {
        return List.of("system_management", "admin");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, AIAccount account) {
        String id = asString(arguments.get("id"));
        String toolsRaw = asString(arguments.get("tools"));

        if (id == null || id.isBlank()) {
            return CompletableFuture.completedFuture("Error: Missing 'id'.");
        }
        List<String> toAdd = MCAgentsProvider.parseToolList(toolsRaw);
        if (toAdd.isEmpty()) {
            return CompletableFuture.completedFuture("Error: 'tools' names no tools to add.");
        }

        // Warn about tool names that are not registered so typos are caught early,
        // but still allow them: the tools may be registered later by an extension.
        List<String> unknown = new ArrayList<>();
        for (String tool : toAdd) {
            if (provider.getRegisteredTool(tool) == null) {
                unknown.add(tool);
            }
        }
        String warning = unknown.isEmpty()
                ? ""
                : " Warning: these tools are not currently registered: " + String.join(", ", unknown) + ".";

        if (ToolPermissions.isConsole(account)) {
            // Console: update the console-only prompts.json registry.
            PromptEntry entry = provider.getPrompt(id);
            if (entry == null) {
                return CompletableFuture.completedFuture("Error: Prompt '" + id + "' was not found in prompts.json.");
            }
            List<String> merged = merge(entry.tools(), toAdd);
            if (merged.size() == entry.tools().size()) {
                return CompletableFuture.completedFuture("Prompt '" + id + "' already has all of these tools; nothing was changed.");
            }
            provider.updatePromptTools(id, merged);
            return CompletableFuture.completedFuture("Success: Prompt '" + id + "' is now limited to tools: "
                    + String.join(", ", merged) + "." + warning);
        }

        // Player: update the personal prompt owned by the calling account.
        return provider.getAccountPrompt(account.accountType(), account.accountUuid(), id).thenCompose(promptOpt -> {
            if (promptOpt.isEmpty()) {
                return CompletableFuture.completedFuture("Error: You have no saved prompt named '" + id + "'.");
            }
            List<String> existing = MCAgentsProvider.parseToolList(promptOpt.get().tools());
            List<String> merged = merge(existing, toAdd);
            if (merged.size() == existing.size()) {
                return CompletableFuture.completedFuture("Prompt '" + id + "' already has all of these tools; nothing was changed.");
            }
            return provider.updateAccountPromptTools(account.accountType(), account.accountUuid(), id, String.join(", ", merged))
                    .thenApply(updated -> updated.isEmpty()
                            ? "Error: You have no saved prompt named '" + id + "'."
                            : "Success: Your prompt '" + id + "' is now limited to tools: " + String.join(", ", merged) + "." + warning);
        });
    }

    /** Appends the confirmed tools to the existing list, keeping order and skipping duplicates. */
    private static List<String> merge(List<String> existing, List<String> toAdd) {
        List<String> merged = new ArrayList<>(existing);
        for (String tool : toAdd) {
            if (!merged.contains(tool)) {
                merged.add(tool);
            }
        }
        return merged;
    }

    /**
     * Reads a tool argument as text.
     *
     * @param value The raw argument the AI supplied.
     * @return The value as a string, or null when the argument is absent.
     */
    private static String asString(Object value) {
        return value == null ? null : value.toString();
    }
}
