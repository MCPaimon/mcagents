package io.github.mcpaimon.mcagents.common.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcpaimon.mcagents.common.ProviderSettings;

import java.util.List;
import java.util.Locale;

/** Builds the body of one chat completions call: a system message, a user message and tools. */
final class ChatRequest {

    private final JsonObject body = new JsonObject();

    ChatRequest(ModelAccess access, String instructions, String user) {
        String system = access.isGuarded() ? access.guard().trim() + "\n\n" + instructions : instructions;
        this.body.addProperty("model", access.model());
        JsonArray messages = new JsonArray();
        messages.add(message("system", supportsExplicitCaching(access) ? cached(system) : new JsonPrimitive(system)));
        messages.add(message("user", new JsonPrimitive(user)));
        this.body.add("messages", messages);
    }

    /** Makes the AI call one function, so its answer is always a list of names. */
    ChatRequest forceSelection(String function, String description, String argument) {
        JsonArray tools = new JsonArray();
        tools.add(function(function, description, "{ \"type\": \"object\", \"properties\": { \"" + argument
                + "\": { \"type\": \"array\", \"items\": { \"type\": \"string\" } } }, \"required\": [\"" + argument + "\"] }"));
        this.body.add("tools", tools);
        JsonObject name = new JsonObject();
        name.addProperty("name", function);
        JsonObject choice = new JsonObject();
        choice.addProperty("type", "function");
        choice.add("function", name);
        this.body.add("tool_choice", choice);
        return this;
    }

    /** Lets the AI call any of the tools. */
    ChatRequest offer(List<AgentTool> tools) {
        if (!tools.isEmpty()) {
            JsonArray offered = new JsonArray();
            for (AgentTool tool : tools) {
                offered.add(function(tool.getName(), tool.getDescription(), tool.getParametersJsonSchema()));
            }
            this.body.add("tools", offered);
            this.body.addProperty("tool_choice", "auto");
        }
        return this;
    }

    @Override
    public String toString() {
        return this.body.toString();
    }

    /**
     * Whether the model reuses a cached prompt prefix only when it is marked, as
     * Anthropic Claude and Google Gemini do on OpenRouter. The others cache an
     * identical prefix by themselves, and another provider may refuse the mark.
     */
    private static boolean supportsExplicitCaching(ModelAccess access) {
        String name = access.model().toLowerCase(Locale.ROOT);
        return ProviderSettings.DEFAULT_URL.equals(access.url()) && (name.contains("claude") || name.contains("anthropic") || name.contains("gemini"));
    }

    private static JsonArray cached(String content) {
        JsonObject control = new JsonObject();
        control.addProperty("type", "ephemeral");
        JsonObject part = new JsonObject();
        part.addProperty("type", "text");
        part.addProperty("text", content);
        part.add("cache_control", control);
        JsonArray parts = new JsonArray();
        parts.add(part);
        return parts;
    }

    private static JsonObject message(String role, JsonElement content) {
        JsonObject message = new JsonObject();
        message.addProperty("role", role);
        message.add("content", content);
        return message;
    }

    private static JsonObject function(String name, String description, String schema) {
        JsonObject function = new JsonObject();
        function.addProperty("name", name);
        function.addProperty("description", description);
        function.add("parameters", JsonParser.parseString(schema));
        JsonObject tool = new JsonObject();
        tool.addProperty("type", "function");
        tool.add("function", function);
        return tool;
    }
}
