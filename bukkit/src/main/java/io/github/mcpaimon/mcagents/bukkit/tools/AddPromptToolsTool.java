package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.prompt.ToolNames;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/** Adds tools to a saved prompt: the server's in prompts.json, an account's in the database. */
final class AddPromptToolsTool extends PromptTool {

    AddPromptToolsTool(MCAgentsProvider provider) {
        super(provider);
    }

    @Override
    public String getName() {
        return "add_prompt_tools";
    }

    @Override
    public String getDescription() {
        return "Adds tools to an existing reusable prompt. Only call this after the prompt owner has explicitly confirmed which suggested tools to add; never add tools the owner has not agreed to. The server updates prompts.json; players update their own personal prompt.";
    }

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

    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
        String id = ToolArguments.text(arguments, "id");
        if (id.isEmpty()) {
            return CompletableFuture.completedFuture("Error: Missing 'id'.");
        }
        List<String> added = ToolNames.parse(ToolArguments.text(arguments, "tools"));
        if (added.isEmpty()) {
            return CompletableFuture.completedFuture("Error: 'tools' names no tools to add.");
        }

        String missing = caller.isServer() ? "Error: Prompt '" + id + "' was not found in prompts.json."
                : "Error: You have no saved prompt named '" + id + "'.";
        return this.provider.savedPrompt(caller, id).thenCompose(found -> found
                .map(prompt -> add(caller, prompt, added, missing))
                .orElseGet(() -> CompletableFuture.completedFuture(missing)));
    }

    private CompletableFuture<String> add(ToolCaller caller, SavedPrompt prompt, List<String> added, String missing) {
        List<String> merged = Stream.concat(prompt.tools().stream(), added.stream()).distinct().toList();
        if (merged.equals(prompt.tools())) {
            return CompletableFuture.completedFuture("Prompt '" + prompt.id() + "' already has all of these tools; nothing was changed.");
        }
        return this.provider.updatePromptTools(caller, prompt.id(), merged).thenApply(updated -> updated
                ? "Success: " + (caller.isServer() ? "Prompt" : "Your prompt") + " '" + prompt.id()
                        + "' is now limited to tools: " + ToolNames.join(merged) + "." + unknownToolsWarning(added)
                : missing);
    }
}
