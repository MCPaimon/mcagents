package io.github.mcpaimon.mcagents.common.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.regex.Pattern;

/** Turns the JSON in an answer into words. A model can forget a rule in its prompt, but a player never sees JSON. */
public final class PlainAnswer {

    /** What a player reads when the answer was nothing but a tool call. */
    static final String NOTHING_LEFT = "The AI gave no readable answer. Before you ask for a change again, ask what was done.";

    /** What is left around JSON that was taken out. */
    private static final Pattern EMPTY = Pattern.compile("(```|~~~)\\w*\\s*\\1|</?tool_call>");

    private PlainAnswer() {
    }

    /**
     * Writes values as lines and takes tool calls and schemas out.
     *
     * @param answer The answer of the AI.
     * @return The answer without JSON.
     */
    public static String of(String answer) {
        StringBuilder plain = new StringBuilder();
        int done = 0;
        for (JsonText.Part part : JsonText.in(answer)) {
            plain.append(answer, done, part.start()).append(String.join("\n", JsonWords.lines(forPeople(part.json()))));
            done = part.end();
        }
        if (done == 0) {
            return answer;
        }
        String text = EMPTY.matcher(plain.append(answer.substring(done))).replaceAll("").trim();
        return text.isEmpty() ? NOTHING_LEFT : text;
    }

    private static JsonElement forPeople(JsonElement json) {
        if (json instanceof JsonObject object) {
            return WrittenCalls.isForMachines(object) ? new JsonObject() : object;
        }
        JsonArray kept = new JsonArray();
        json.getAsJsonArray().forEach(value -> {
            if (!(value instanceof JsonObject object && WrittenCalls.isForMachines(object))) {
                kept.add(value);
            }
        });
        return kept;
    }
}
