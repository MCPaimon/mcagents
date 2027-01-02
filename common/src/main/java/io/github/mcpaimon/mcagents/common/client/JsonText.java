package io.github.mcpaimon.mcagents.common.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the JSON that a model wrote into a text. */
final class JsonText {

    /** An object with a quoted name, or a list of such objects. A word in brackets is no JSON. */
    private static final Pattern START = Pattern.compile("\\{\\s*\"|\\[\\s*\\{\\s*\"");

    private JsonText() {
    }

    /**
     * One piece of JSON.
     *
     * @param start Where it starts.
     * @param end   Where the text goes on.
     * @param json  What it says.
     */
    record Part(int start, int end, JsonElement json) {
    }

    /** {@return every piece of JSON in a text, in its order} */
    static List<Part> in(String text) {
        List<Part> parts = new ArrayList<>();
        Matcher start = START.matcher(text);
        int from = 0;
        while (start.find(from)) {
            int end = end(text, start.start());
            JsonElement json = end < 0 ? null : parse(text.substring(start.start(), end));
            if (json != null) {
                parts.add(new Part(start.start(), end, json));
            }
            from = json == null ? start.start() + 1 : end;
        }
        return parts;
    }

    private static JsonElement parse(String text) {
        try {
            return JsonParser.parseString(text);
        } catch (JsonParseException e) {
            return null;
        }
    }

    /** {@return where the bracket at a place is closed, or -1} */
    private static int end(String text, int start) {
        int depth = 0;
        boolean quoted = false;
        for (int i = start; i < text.length(); i++) {
            char sign = text.charAt(i);
            if (quoted) {
                if (sign == '\\') {
                    i++;
                } else if (sign == '"') {
                    quoted = false;
                }
            } else if (sign == '"') {
                quoted = true;
            } else if (sign == '{' || sign == '[') {
                depth++;
            } else if ((sign == '}' || sign == ']') && --depth == 0) {
                return i + 1;
            }
        }
        return -1;
    }
}
