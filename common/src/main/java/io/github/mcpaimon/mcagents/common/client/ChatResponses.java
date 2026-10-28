package io.github.mcpaimon.mcagents.common.client;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reads what {@link MCAgentsAPIClient} needs out of an OpenAI-compatible chat
 * completions response: the token usage, the message text, and the tool calls.
 *
 * <p>Every reader tolerates a response without {@code choices}, returning an
 * empty result rather than failing, so the stage that called it decides what
 * an empty answer means.</p>
 */
final class ChatResponses {

    /**
     * Prevents instantiation: this class is a holder of static readers.
     */
    private ChatResponses() {
    }

    /** Reads the prompt/completion/total token counts from a response's {@code usage} object. */
    static int[] readUsage(JsonObject jsonResponse) {
        int promptTokens = 0, completionTokens = 0, totalTokens = 0;
        if (jsonResponse.has("usage") && jsonResponse.get("usage").isJsonObject()) {
            JsonObject usage = jsonResponse.getAsJsonObject("usage");
            promptTokens = usage.has("prompt_tokens") ? usage.get("prompt_tokens").getAsInt() : 0;
            completionTokens = usage.has("completion_tokens") ? usage.get("completion_tokens").getAsInt() : 0;
            totalTokens = usage.has("total_tokens") ? usage.get("total_tokens").getAsInt() : 0;
        }
        return new int[]{promptTokens, completionTokens, totalTokens};
    }

    /**
     * Reads the text of the first choice's message.
     *
     * @param jsonResponse The parsed response.
     * @return The message content, or null when the response carries none.
     */
    static String readContent(JsonObject jsonResponse) {
        JsonObject messageObj = firstMessage(jsonResponse);
        if (messageObj != null && messageObj.has("content") && !messageObj.get("content").isJsonNull()) {
            return messageObj.get("content").getAsString();
        }
        return null;
    }

    /**
     * Reads a string array argument from every call of one forced function,
     * such as the {@code categories} of {@code select_categories}.
     *
     * @param jsonResponse The parsed response.
     * @param functionName The function whose calls are read; calls to anything else are ignored.
     * @param argument     The array argument to collect.
     * @return The collected strings, in call order; empty when there are none.
     */
    static List<String> readStringArrayArgument(JsonObject jsonResponse, String functionName, String argument) {
        List<String> values = new ArrayList<>();
        for (JsonElement callElement : toolCalls(jsonResponse)) {
            JsonObject functionCall = callElement.getAsJsonObject().getAsJsonObject("function");
            if (functionName.equals(functionCall.get("name").getAsString())) {
                String argumentsStr = functionCall.get("arguments").getAsString();
                JsonObject argsObj = JsonParser.parseString(argumentsStr).getAsJsonObject();
                if (argsObj.has(argument) && argsObj.get(argument).isJsonArray()) {
                    for (JsonElement element : argsObj.getAsJsonArray(argument)) {
                        values.add(element.getAsString());
                    }
                }
            }
        }
        return values;
    }

    /**
     * Reads every tool call with its arguments; a call with blank arguments
     * gets an empty map.
     *
     * @param jsonResponse The parsed response.
     * @param gson         The codec the arguments are decoded with.
     * @return The tool calls, in the order the model made them.
     */
    static List<MCAgentsProvider.ToolCall> readToolCalls(JsonObject jsonResponse, Gson gson) {
        List<MCAgentsProvider.ToolCall> toolCallsList = new ArrayList<>();
        for (JsonElement callElement : toolCalls(jsonResponse)) {
            JsonObject functionCall = callElement.getAsJsonObject().getAsJsonObject("function");
            String name = functionCall.get("name").getAsString();
            String argumentsStr = functionCall.get("arguments").getAsString();

            if (argumentsStr == null || argumentsStr.isBlank()) {
                argumentsStr = "{}";
            }

            Map<String, Object> args = gson.fromJson(argumentsStr, new TypeToken<Map<String, Object>>(){}.getType());
            toolCallsList.add(new MCAgentsProvider.ToolCall(name, args));
        }
        return toolCallsList;
    }

    /**
     * Gets the {@code tool_calls} of the first choice's message.
     *
     * @return The calls, empty when the message made none.
     */
    private static JsonArray toolCalls(JsonObject jsonResponse) {
        JsonObject messageObj = firstMessage(jsonResponse);
        if (messageObj != null && messageObj.has("tool_calls") && !messageObj.get("tool_calls").isJsonNull()) {
            return messageObj.getAsJsonArray("tool_calls");
        }
        return new JsonArray();
    }

    /**
     * Gets the message of the first choice.
     *
     * @return The message, or null when there is no usable first choice.
     */
    private static JsonObject firstMessage(JsonObject jsonResponse) {
        if (jsonResponse.has("choices")) {
            JsonArray choices = jsonResponse.getAsJsonArray("choices");
            if (!choices.isEmpty() && choices.get(0).isJsonObject()) {
                return choices.get(0).getAsJsonObject().getAsJsonObject("message");
            }
        }
        return null;
    }
}
