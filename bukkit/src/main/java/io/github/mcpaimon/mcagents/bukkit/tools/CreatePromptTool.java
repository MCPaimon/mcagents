package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcpaimon.mcagents.common.prompt.AccountPrompts;
import io.github.mcpaimon.mcagents.common.prompt.PromptRegistry;
import io.github.mcpaimon.mcagents.common.prompt.ToolNames;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import io.github.mcpaimon.mcagents.common.workflow.AgentRunner;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Saves a new prompt: the server's into prompts.json, an account's into the database. */
final class CreatePromptTool extends PromptTool {

    private final PromptRegistry serverPrompts;
    private final AccountPrompts accountPrompts;
    private final AgentRunner runner;

    CreatePromptTool(ToolRegistry registry, PromptRegistry serverPrompts, AccountPrompts accountPrompts, AgentRunner runner) {
        super(registry);
        this.serverPrompts = serverPrompts;
        this.accountPrompts = accountPrompts;
        this.runner = runner;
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

        if (caller.isServer()) {
            return this.serverPrompts.register(prompt)
                    ? withSuggestions("Success: Prompt '" + id + "' saved to prompts.json" + outcome, prompt, caller)
                    : CompletableFuture.completedFuture("Error: Prompt '" + id + "' already exists; nothing was changed.");
        }
        return this.accountPrompts.get(caller, id).thenCompose(existing -> existing.isPresent()
                ? CompletableFuture.completedFuture("Error: You already have a prompt named '" + id + "'; nothing was changed.")
                : this.accountPrompts.add(caller, prompt).thenCompose(saved ->
                        withSuggestions("Success: Personal prompt '" + id + "' saved" + outcome, prompt, caller)));
    }

    /** Names other tools that might fit. The owner decides; none is added here. */
    private CompletableFuture<String> withSuggestions(String saved, SavedPrompt prompt, ToolCaller caller) {
        List<AgentTool> others = this.registry.all().stream()
                .filter(tool -> !prompt.tools().contains(tool.getName())).toList();
        return this.runner.suggestTools(caller, prompt.prompt(), others).thenApply(suggested -> suggested.isEmpty() ? saved
                : saved + " Suggestion: these registered tools might fit this prompt: " + ToolNames.join(suggested)
                        + ". They were NOT added. Ask the owner whether to add any of them, and only call add_prompt_tools for prompt '"
                        + prompt.id() + "' after the owner confirms; do not add them on your own.");
    }
}
