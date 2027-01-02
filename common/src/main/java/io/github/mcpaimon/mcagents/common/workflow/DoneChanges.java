package io.github.mcpaimon.mcagents.common.workflow;

import io.github.mcpaimon.mcagents.common.client.ToolCall;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The changes one agent already made for one request. The AI is asked again after every round and
 * sometimes asks for the same change once more, which would give an item twice.
 */
final class DoneChanges {

    private final Map<String, String> results = new ConcurrentHashMap<>();

    /** Keeps a change that worked. One that failed may be tried again. */
    void remember(ToolCall call, String result) {
        if (!result.startsWith("Error") && !result.startsWith("It did not work")) {
            this.results.put(key(call), result);
        }
    }

    /** {@return what the AI reads instead of running the same change again, empty when it is new} */
    Optional<String> answerFor(ToolCall call) {
        return Optional.ofNullable(this.results.get(key(call))).map(result ->
                "Already done earlier for this request, so it was not run again. It is complete. Its result was: " + result);
    }

    private static String key(ToolCall call) {
        Map<String, String> arguments = new TreeMap<>();
        call.arguments().forEach((name, value) -> {
            if (value != null) {
                arguments.put(name, plain(value.toString().trim()));
            }
        });
        return call.toolName() + arguments;
    }

    /** A model writes the same number as 18, 18.0 or "18". */
    private static String plain(String value) {
        try {
            return new BigDecimal(value).stripTrailingZeros().toPlainString();
        } catch (NumberFormatException e) {
            return value;
        }
    }
}
