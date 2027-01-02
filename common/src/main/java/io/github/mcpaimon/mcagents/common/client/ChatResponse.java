package io.github.mcpaimon.mcagents.common.client;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads one chat completions reply.
 *
 * @param json The reply.
 */
record ChatResponse(JsonObject json) {

    private static final Gson GSON = new Gson();
    private static final Type ARGUMENTS = new TypeToken<Map<String, Object>>() { }.getType();

    /** {@return the tokens the call used, zero when the reply does not say} */
    TokenUsage usage() {
        if (!this.json.has("usage") || !this.json.get("usage").isJsonObject()) {
            return TokenUsage.NONE;
        }
        JsonObject usage = this.json.getAsJsonObject("usage");
        return new TokenUsage(number(usage, "prompt_tokens"), number(usage, "completion_tokens"), number(usage, "total_tokens"));
    }

    /** {@return the answer text} */
    String content() {
        JsonElement content = message().get("content");
        if (content == null || content.isJsonNull()) {
            throw new IllegalStateException("Unexpected response format from AI (no message content in choices).");
        }
        return content.getAsString();
    }

    /** {@return the strings in one array argument of every call of a function} */
    List<String> selection(String function, String argument) {
        List<String> values = new ArrayList<>();
        for (JsonObject call : calls()) {
            if (function.equals(call.get("name").getAsString())) {
                JsonElement selected = JsonParser.parseString(call.get("arguments").getAsString()).getAsJsonObject().get(argument);
                if (selected != null && selected.isJsonArray()) {
                    selected.getAsJsonArray().forEach(value -> values.add(value.getAsString()));
                }
            }
        }
        return values;
    }

    /**
     * Reads the tools the AI asked to run. Some models write a call as text, and it counts too.
     *
     * @param offered The names of the tools it was shown.
     * @return The calls.
     */
    List<ToolCall> toolCalls(Set<String> offered) {
        List<JsonObject> calls = calls();
        JsonElement content = message().get("content");
        if (calls.isEmpty() && content != null && content.isJsonPrimitive()) {
            return WrittenCalls.in(content.getAsString(), offered);
        }
        return calls.stream()
                .map(call -> new ToolCall(call.get("name").getAsString(),
                        GSON.fromJson(call.get("arguments").getAsString(), ARGUMENTS)))
                .toList();
    }

    private List<JsonObject> calls() {
        JsonElement calls = message().get("tool_calls");
        if (calls == null || calls.isJsonNull()) {
            return List.of();
        }
        return calls.getAsJsonArray().asList().stream()
                .map(call -> call.getAsJsonObject().getAsJsonObject("function")).toList();
    }

    private JsonObject message() {
        JsonArray choices = this.json.getAsJsonArray("choices");
        return choices == null || choices.isEmpty() ? new JsonObject()
                : choices.get(0).getAsJsonObject().getAsJsonObject("message");
    }

    private static int number(JsonObject usage, String key) {
        return usage.has(key) ? usage.get(key).getAsInt() : 0;
    }
}
