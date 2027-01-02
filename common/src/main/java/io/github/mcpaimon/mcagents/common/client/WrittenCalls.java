package io.github.mcpaimon.mcagents.common.client;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** Reads the tool calls that some models write as text instead of making them. */
final class WrittenCalls {

    private static final List<String> NAMES = List.of("name", "tool", "tool_name", "function");
    private static final List<String> ARGUMENTS = List.of("arguments", "parameters", "input");

    private WrittenCalls() {
    }

    /**
     * Reads the calls in a text.
     *
     * @param text    What the model wrote.
     * @param offered The names of the tools it was shown; any other name is no call.
     * @return The calls.
     */
    static List<ToolCall> in(String text, Set<String> offered) {
        return JsonText.in(text).stream().flatMap(part -> objects(part.json())).map(WrittenCalls::read)
                .flatMap(Optional::stream).filter(call -> offered.contains(call.toolName())).toList();
    }

    /** {@return whether an object is a call or describes a tool, which is nothing for a person to read} */
    static boolean isForMachines(JsonObject object) {
        return read(object).isPresent() || isSchema(object) || ARGUMENTS.stream().anyMatch(name -> isSchema(object.get(name)))
                || object.has("tool_calls") || object.get("function") instanceof JsonObject function && isForMachines(function);
    }

    private static Stream<JsonObject> objects(JsonElement json) {
        if (json.isJsonArray()) {
            return json.getAsJsonArray().asList().stream().flatMap(WrittenCalls::objects);
        }
        if (!(json instanceof JsonObject object)) {
            return Stream.empty();
        }
        if (object.has("tool_calls")) {
            return objects(object.get("tool_calls"));
        }
        return Stream.of(object.get("function") instanceof JsonObject function ? function : object);
    }

    private static Optional<ToolCall> read(JsonObject object) {
        Optional<String> name = NAMES.stream().map(object::get).filter(WrittenCalls::isText).map(JsonElement::getAsString).findFirst();
        Optional<JsonObject> arguments = ARGUMENTS.stream().map(object::get).filter(JsonObject.class::isInstance)
                .map(JsonObject.class::cast).findFirst().filter(values -> !isSchema(values));
        return name.flatMap(tool -> arguments.map(values ->
                new ToolCall(tool, new Gson().fromJson(values, new TypeToken<Map<String, Object>>() { }.getType()))));
    }

    private static boolean isText(JsonElement json) {
        return json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isString();
    }

    private static boolean isSchema(JsonElement json) {
        return json instanceof JsonObject object && object.get("properties") instanceof JsonObject && object.has("type");
    }
}
