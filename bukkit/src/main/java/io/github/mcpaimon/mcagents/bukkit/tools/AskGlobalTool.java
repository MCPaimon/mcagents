package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.tools.ToolAccess;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Asks the central server's own agent, on the caller's key and model. */
final class AskGlobalTool implements AgentTool {

    static final String CATEGORY = "knowledge";
    static final String CATEGORY_DESCRIPTION =
            "Tools that look things up outside this server: the network-wide knowledge store and the web.";

    /** The node of MCLog that lets a player search the log. */
    private static final String LOG_PERMISSION = "mcvassago.mclog.search";

    private final MCAgentsProvider provider;

    AskGlobalTool(MCAgentsProvider provider) {
        this.provider = provider;
    }

    @Override
    public String getName() {
        return "ask_global";
    }

    @Override
    public String getDescription() {
        return "Asks the central server's agent a question it can answer with data this server does not have: "
                + "it searches the network-wide knowledge store (RAG over logs and knowledge pages shared by every "
                + "server) and the web, then answers with its sources. Use it for facts, history across servers, "
                + "or anything that needs a web search. Provide 'question' as a complete, self-contained question.";
    }

    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"question\": { \"type\": \"string\", \"description\": \"The complete question for the central agent.\" }"
                + "  },"
                + "  \"required\": [\"question\"]"
                + "}";
    }

    @Override
    public List<String> getCategories() {
        return List.of(CATEGORY);
    }

    @Override
    public String getPermission() {
        return ToolAccess.defaultPermission(getName());
    }

    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
        String question = ToolArguments.text(arguments, "question");
        if (question.isEmpty()) {
            return CompletableFuture.completedFuture("Error: Provide a 'question'.");
        }
        return this.provider.askGlobalAgent(caller, question, mayReadLogs(caller));
    }

    /** The log holds what every player of the network wrote, so it follows the search permission of MCLog. */
    private static boolean mayReadLogs(ToolCaller caller) {
        return caller.isServer() || caller.playerUuid().map(Bukkit::getPlayer)
                .filter(player -> player.hasPermission(LOG_PERMISSION)).isPresent();
    }
}
