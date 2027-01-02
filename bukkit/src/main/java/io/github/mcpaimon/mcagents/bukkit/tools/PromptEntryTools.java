package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.FunctionTool;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.prompt.ToolNames;
import io.github.mcpaimon.mcagents.tools.ToolAccess;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Reads, changes and deletes a saved prompt of the caller: the server's or their own. */
final class PromptEntryTools {

    private static final String CATEGORY = "system_management";
    private static final String ID = "\"id\":{\"type\":\"string\",\"description\":\"The id of the prompt\"}";

    private final MCAgentsProvider provider;

    private PromptEntryTools(MCAgentsProvider provider) {
        this.provider = provider;
    }

    static List<AgentTool> create(MCAgentsProvider provider) {
        PromptEntryTools tools = new PromptEntryTools(provider);
        return List.of(
                new FunctionTool("read_prompt", "Shows a saved prompt of the caller: its text and its tools. Without an id it lists the "
                        + "ids of their prompts.",
                        "{\"type\":\"object\",\"properties\":{" + ID + "}}",
                        CATEGORY, ToolAccess.defaultPermission("read_prompt"), false, tools::read),
                new FunctionTool("edit_prompt", "Changes the text or the tools of a saved prompt of the caller. Give only what shall change.",
                        "{\"type\":\"object\",\"properties\":{" + ID + ",\"prompt\":{\"type\":\"string\",\"description\":\"The new text\"},"
                                + "\"tools\":{\"type\":\"string\",\"description\":\"The names of all tools it may use, with commas between "
                                + "them, or 'all' for no limit\"}},\"required\":[\"id\"]}",
                        CATEGORY, ToolAccess.defaultPermission("edit_prompt"), true, tools::edit),
                new FunctionTool("delete_prompt", "Deletes a saved prompt of the caller for good.",
                        "{\"type\":\"object\",\"properties\":{" + ID + "},\"required\":[\"id\"]}",
                        CATEGORY, ToolAccess.defaultPermission("delete_prompt"), true, tools::delete));
    }

    private CompletableFuture<String> read(Map<String, Object> arguments, ToolCaller caller) {
        String id = ToolArguments.text(arguments, "id");
        if (id.isEmpty()) {
            return this.provider.promptIds(caller).thenApply(ids -> ids.isEmpty() ? "There are no saved prompts."
                    : "Saved prompts: " + String.join(", ", ids));
        }
        return this.provider.savedPrompt(caller, id).thenApply(found -> found.map(prompt -> "Prompt: " + id + "\nTools: "
                + (prompt.tools().isEmpty() ? "all" : ToolNames.join(prompt.tools())) + "\nText: " + prompt.prompt())
                .orElse(missing(id)));
    }

    private CompletableFuture<String> edit(Map<String, Object> arguments, ToolCaller caller) {
        String id = ToolArguments.text(arguments, "id");
        String text = ToolArguments.text(arguments, "prompt");
        String tools = ToolArguments.text(arguments, "tools");
        if (text.isEmpty() && tools.isEmpty()) {
            return CompletableFuture.completedFuture("Error: Give the new text or the new tools.");
        }
        return this.provider.savedPrompt(caller, id).thenCompose(found -> found.isEmpty()
                ? CompletableFuture.completedFuture(missing(id))
                : this.provider.updatePrompt(caller, new SavedPrompt(id, text.isEmpty() ? found.get().prompt() : text,
                        tools.isEmpty() ? found.get().tools() : tools.equalsIgnoreCase("all") ? List.of() : ToolNames.parse(tools)))
                        .thenApply(changed -> changed ? "Success: The prompt '" + id + "' was changed." : missing(id)));
    }

    private CompletableFuture<String> delete(Map<String, Object> arguments, ToolCaller caller) {
        String id = ToolArguments.text(arguments, "id");
        return this.provider.deletePrompt(caller, id)
                .thenApply(deleted -> deleted ? "Success: The prompt '" + id + "' was deleted." : missing(id));
    }

    private static String missing(String id) {
        return "Error: There is no saved prompt named '" + id + "'.";
    }
}
