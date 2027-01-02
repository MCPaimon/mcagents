package io.github.mcpaimon.mcagents.common.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Writes the values of a JSON object as lines a player can read. */
public final class JsonWords {

    private static final String INDENT = "  ";

    private JsonWords() {
    }

    /**
     * Writes each value on a line of its own, and what is inside a value below it.
     *
     * @param json The object or list.
     * @return The lines, such as {@code Display name: Zombie Slayer}.
     */
    public static List<String> lines(JsonElement json) {
        List<String> lines = new ArrayList<>();
        if (json instanceof JsonObject object) {
            object.entrySet().forEach(entry -> add(lines, label(entry.getKey()) + ":", entry.getValue()));
        } else if (json.isJsonArray()) {
            json.getAsJsonArray().forEach(value -> add(lines, "-", value));
        } else {
            lines.add(value(json));
        }
        return lines;
    }

    private static void add(List<String> lines, String label, JsonElement value) {
        List<String> below = value instanceof JsonObject || value.isJsonArray() ? lines(value) : List.of();
        if (below.isEmpty()) {
            lines.add(label + ' ' + value(value));
        } else {
            lines.add(label);
            below.forEach(line -> lines.add(INDENT + line));
        }
    }

    /**
     * Writes a name of a program as words.
     *
     * @param name Such as {@code display_name}.
     * @return Such as {@code Display name}.
     */
    public static String label(String name) {
        String words = name.replaceAll("([a-z0-9])([A-Z])", "$1 $2").replace('_', ' ').replace('-', ' ').trim().toLowerCase(Locale.ROOT);
        return words.isEmpty() ? name : words.substring(0, 1).toUpperCase(Locale.ROOT) + words.substring(1);
    }

    private static String value(JsonElement json) {
        if (!(json instanceof JsonPrimitive value)) {
            return "none";
        }
        if (value.isBoolean()) {
            return value.getAsBoolean() ? "yes" : "no";
        }
        return value.isNumber() ? number(value.getAsString()) : value.getAsString();
    }

    /** Gson reads 2 as 2.0. */
    private static String number(String text) {
        try {
            return new BigDecimal(text).stripTrailingZeros().toPlainString();
        } catch (NumberFormatException e) {
            return text;
        }
    }
}
