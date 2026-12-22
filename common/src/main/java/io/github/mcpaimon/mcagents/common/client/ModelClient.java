package io.github.mcpaimon.mcagents.common.client;

import io.github.mcengine.mclibs.api.agent.AgentTool;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * The single AI calls an agent run is made of. A call the API refused, or that
 * never got through, fails its future.
 */
public interface ModelClient {

    /**
     * Picks every category a prompt needs tools from.
     *
     * @param access     What the call runs on.
     * @param prompt     The prompt.
     * @param categories The category descriptions by id.
     * @return A future holding the chosen ids.
     */
    CompletableFuture<ModelReply<List<String>>> selectCategories(ModelAccess access, String prompt, Map<String, String> categories);

    /**
     * Picks the tools a prompt needs from their names and descriptions alone.
     *
     * @param access What the call runs on.
     * @param prompt The prompt.
     * @param tools  The tools to pick from.
     * @return A future holding the chosen names.
     */
    CompletableFuture<ModelReply<List<String>>> selectTools(ModelAccess access, String prompt, List<AgentTool> tools);

    /**
     * Lets the AI call tools, shown with their full schemas.
     *
     * @param access What the call runs on.
     * @param prompt The prompt.
     * @param tools  The tools it may call.
     * @return A future holding the calls, empty when it needs none.
     */
    CompletableFuture<ModelReply<List<ToolCall>>> decideTools(ModelAccess access, String prompt, List<AgentTool> tools);

    /**
     * Writes the answer to a prompt from what the tools returned.
     *
     * @param access  What the call runs on.
     * @param prompt  The prompt.
     * @param results The results so far.
     * @return A future holding the answer.
     */
    CompletableFuture<ModelReply<String>> answer(ModelAccess access, String prompt, String results);
}
