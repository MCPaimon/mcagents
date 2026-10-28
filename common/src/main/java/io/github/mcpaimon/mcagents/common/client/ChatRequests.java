package io.github.mcpaimon.mcagents.common.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.tools.AITool;

import java.util.List;

/**
 * Builds the pieces of an OpenAI-compatible chat completions body: the
 * messages, with prompt caching where the model supports it, and the tool
 * definitions, forced or offered.
 *
 * <p>Every stage of {@link MCAgentsAPIClient} builds its body from these, so a
 * message or tool is always shaped the same way whichever stage sends it.</p>
 */
final class ChatRequests {

    /**
     * Prevents instantiation: this class is a holder of static builders.
     */
    private ChatRequests() {
    }

    /**
     * Starts a request body for one model.
     *
     * @param modelId The model the request is for.
     * @return A body carrying only the model.
     */
    static JsonObject body(String modelId) {
        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", modelId);
        return requestBody;
    }

    /**
     * Whether the model needs an explicit {@code cache_control} breakpoint to reuse a cached prompt
     * prefix (Anthropic Claude and Google Gemini on OpenRouter). Providers with automatic caching
     * (OpenAI, DeepSeek, Grok, Groq, and others) reuse identical prefixes with no extra fields, so
     * they need no change here.
     */
    static boolean supportsExplicitCaching(String modelId) {
        if (modelId == null) return false;
        String m = modelId.toLowerCase();
        return m.contains("claude") || m.contains("anthropic") || m.contains("gemini");
    }

    /**
     * Adds the system message to the request. For models that support explicit prompt caching the
     * system content is sent as a content part carrying a {@code cache_control} breakpoint, so the
     * repeated workflow calls (category selection, tool selection, tool decision) can reuse the
     * cached prefix. Below a provider's minimum cacheable size the breakpoint is ignored, so this
     * is always safe; other models receive the plain string content unchanged.
     */
    static void addSystemMessage(JsonArray messages, String content, String modelId) {
        messages.add(message("system", content, supportsExplicitCaching(modelId)));
    }

    /**
     * Adds one conversation turn to the request. When {@code cacheBreakpoint} is set the content
     * is sent as a content part carrying a {@code cache_control} marker, telling OpenRouter to
     * cache the entire message prefix up to this turn. Placing the breakpoint on the last prior
     * turn lets every follow-up request reuse the previous turn's cached prefix, since the older
     * conversation never changes.
     */
    static void addChatTurn(JsonArray messages, MCAgentsProvider.ChatMessage turn, boolean cacheBreakpoint) {
        messages.add(message(turn.role(), turn.content(), cacheBreakpoint));
    }

    /**
     * Adds a plain user message to the request.
     *
     * @param messages The message list being built.
     * @param content  The user's text.
     */
    static void addUserMessage(JsonArray messages, String content) {
        messages.add(message("user", content, false));
    }

    /**
     * Offers the model one function and forces it to call that function, so
     * the answer arrives as strict JSON arguments rather than prose.
     *
     * @param requestBody  The body being built.
     * @param name         The function name.
     * @param description  What the function is for.
     * @param schemaJson   The JSON schema of its arguments.
     */
    static void forceFunction(JsonObject requestBody, String name, String description, String schemaJson) {
        JsonArray toolsArray = new JsonArray();
        toolsArray.add(function(name, description, schemaJson));
        requestBody.add("tools", toolsArray);

        JsonObject toolChoice = new JsonObject();
        toolChoice.addProperty("type", "function");
        JsonObject toolChoiceFunc = new JsonObject();
        toolChoiceFunc.addProperty("name", name);
        toolChoice.add("function", toolChoiceFunc);
        requestBody.add("tool_choice", toolChoice);
    }

    /**
     * Offers the model every tool with its full schema and lets it choose
     * which, if any, to call. Nothing is added when there are no tools.
     *
     * @param requestBody The body being built.
     * @param tools       The tools to offer; may be null or empty.
     */
    static void offerTools(JsonObject requestBody, List<AITool> tools) {
        if (tools == null || tools.isEmpty()) {
            return;
        }
        JsonArray toolsArray = new JsonArray();
        for (AITool tool : tools) {
            toolsArray.add(function(tool.getName(), tool.getDescription(), tool.getParametersJsonSchema()));
        }
        requestBody.add("tools", toolsArray);
        requestBody.addProperty("tool_choice", "auto");
    }

    /**
     * Builds one function definition in the OpenAI tool shape.
     */
    private static JsonObject function(String name, String description, String schemaJson) {
        JsonObject functionObj = new JsonObject();
        functionObj.addProperty("name", name);
        functionObj.addProperty("description", description);
        functionObj.add("parameters", JsonParser.parseString(schemaJson));

        JsonObject toolObj = new JsonObject();
        toolObj.addProperty("type", "function");
        toolObj.add("function", functionObj);
        return toolObj;
    }

    /**
     * Builds one message, as a plain string or as a text part carrying a
     * {@code cache_control} breakpoint.
     */
    private static JsonObject message(String role, String content, boolean cacheBreakpoint) {
        JsonObject messageObj = new JsonObject();
        messageObj.addProperty("role", role);
        if (cacheBreakpoint) {
            JsonObject textPart = new JsonObject();
            textPart.addProperty("type", "text");
            textPart.addProperty("text", content);
            JsonObject cacheControl = new JsonObject();
            cacheControl.addProperty("type", "ephemeral");
            textPart.add("cache_control", cacheControl);
            JsonArray contentArr = new JsonArray();
            contentArr.add(textPart);
            messageObj.add("content", contentArr);
        } else {
            messageObj.addProperty("content", content);
        }
        return messageObj;
    }
}
