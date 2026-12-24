package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.prompt.ToolNames;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Saves a new prompt: the server's into prompts.json, an account's into the database. */
final class CreatePromptTool extends PromptTool {

    CreatePromptTool(MCAgentsProvider provider) {
        super(provider);
    }

    @Override
    public String getName() {
        return "create_prompt";
    }

    @Override
    public String getDescription() {
        return "Creates and saves a new reusable prompt, optionally limited to specific tools. The server saves server prompts into prompts.json; players save personal prompts into the database. Existing prompt ids are never overwritten. The result may include a batched suggestion of fitting tools; they are not added automatically and require the owner's confirmation.";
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
    public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
        String id = ToolArguments.text(arguments, "id");
        String text = ToolArguments.text(arguments, "prompt");
        if (id.isEmpty()) {
            return CompletableFuture.completedFuture("Error: Missing 'id'.");
        }
        if (text.isEmpty()) {
            return CompletableFuture.completedFuture("Error: Missing 'prompt'.");
        }
        SavedPrompt prompt = new SavedPrompt(id, text, ToolNames.parse(ToolArguments.text(arguments, "tools")));
        String outcome = (prompt.tools().isEmpty() ? " (full workflow)."
                : " limited to tools: " + ToolNames.join(prompt.tools()) + ".") + unknownToolsWarning(prompt.tools());

        String saved = (caller.isServer() ? "Success: Prompt '" + id + "' saved to prompts.json"
                : "Success: Personal prompt '" + id + "' saved") + outcome;
        String taken = (caller.isServer() ? "Error: Prompt '" + id + "' already exists"
                : "Error: You already have a prompt named '" + id + "'") + "; nothing was changed.";
        return this.provider.createPrompt(caller, prompt).thenCompose(created -> created
                ? withSuggestions(saved, prompt, caller) : CompletableFuture.completedFuture(taken));
    }

    /** Names other tools that might fit. The owner decides; none is added here. */
    private CompletableFuture<String> withSuggestions(String saved, SavedPrompt prompt, ToolCaller caller) {
        return this.provider.suggestTools(caller, prompt).thenApply(suggested -> suggested.isEmpty() ? saved
                : saved + " Suggestion: these registered tools might fit this prompt: " + ToolNames.join(suggested)
                        + ". They were NOT added. Ask the owner whether to add any of them, and only call add_prompt_tools for prompt '"
                        + prompt.id() + "' after the owner confirms; do not add them on your own.");
    }
}
