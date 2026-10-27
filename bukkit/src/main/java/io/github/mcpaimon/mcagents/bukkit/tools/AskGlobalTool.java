package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.tools.AITool;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Tool that asks the central server's own agent a question.
 *
 * <p>MCAgents runs two brains when {@code database.type} is {@code central}: its own manager
 * and workers on this game server, and a second agent on the central server that can search the
 * network-wide knowledge store (MCLog's log and the knowledge pages) and the web. This tool is
 * how the first hands a question to the second. The caller's own OpenRouter key travels with the
 * question, so it is open to every caller and needs no OP check: nobody spends a key that is not
 * theirs. It is registered only when the central agent is available.</p>
 */
public class AskGlobalTool implements AITool {

    /**
     * The category this tool is listed under.
     */
    public static final String CATEGORY = "knowledge";

    /**
     * What the {@link #CATEGORY} category holds, registered alongside the tool.
     */
    public static final String CATEGORY_DESCRIPTION =
            "Tools that look things up outside this server: the network-wide knowledge store and the web.";

    /**
     * The provider the question is sent through.
     */
    private final MCAgentsProvider provider;

    /**
     * Constructs the tool.
     *
     * @param provider The provider the question is sent through.
     */
    public AskGlobalTool(MCAgentsProvider provider) {
        this.provider = provider;
    }

    /** {@inheritDoc} */
    @Override
    public String getName() { return "ask_global"; }

    /** {@inheritDoc} */
    @Override
    public String getDescription() {
        return "Asks the central server's agent a question it can answer with data this server does not have: "
                + "it searches the network-wide knowledge store (RAG over logs and knowledge pages shared by every "
                + "server) and the web, then answers with its sources. Use it for facts, history across servers, "
                + "or anything that needs a web search. Provide 'question' as a complete, self-contained question.";
    }

    /** {@inheritDoc} */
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

    /** {@inheritDoc} */
    @Override
    public List<String> getCategories() {
        return List.of(CATEGORY);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, AIAccount account) {
        Object question = arguments.get("question");
        if (question == null || question.toString().isBlank()) {
            return CompletableFuture.completedFuture("Error: Provide a 'question'.");
        }
        return provider.askGlobal(question.toString(), account);
    }
}
