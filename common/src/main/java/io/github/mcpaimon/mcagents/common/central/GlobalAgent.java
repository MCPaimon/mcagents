package io.github.mcpaimon.mcagents.common.central;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.mcengine.mclibs.common.central.CentralHttpClient;
import io.github.mcengine.mclibs.common.text.ErrorText;

import java.net.http.HttpResponse;
import java.util.concurrent.CompletableFuture;

/**
 * The central server's own agent. It searches the network-wide knowledge store
 * and the web, and spends the key it is sent for that one question.
 */
public final class GlobalAgent {

    private final CentralHttpClient http;

    /**
     * Creates the client of the agent.
     *
     * @param http The client of the central server.
     */
    public GlobalAgent(CentralHttpClient http) {
        this.http = http;
    }

    /**
     * Asks a question.
     *
     * @param question The question.
     * @param key      The API key the answer is paid with.
     * @param model    The model that answers; blank for the central server's choice.
     * @param apiUrl   The API the key belongs to; null for OpenRouter.
     * @param includeLogs Whether the answer may use the log of the whole network.
     * @return A future holding the answer with its sources, or a text starting
     *         with {@code Error}. It never fails.
     */
    public CompletableFuture<String> ask(String question, String key, String model, String apiUrl, boolean includeLogs) {
        JsonObject body = new JsonObject();
        body.addProperty("question", question);
        body.addProperty("token", key);
        body.addProperty("include_logs", includeLogs);
        if (model != null && !model.isBlank()) {
            body.addProperty("model", model);
        }
        if (apiUrl != null) {
            body.addProperty("api_url", apiUrl);
        }
        return this.http.send("POST", "/api/mcagents/ask_global", body)
                .thenApply(GlobalAgent::render)
                .exceptionally(error -> "Error: Could not reach the central server: " + ErrorText.of(error));
    }

    private static String render(HttpResponse<String> response) {
        JsonObject reply = parse(response.body());
        if (response.statusCode() >= 400) {
            String message = errorMessage(reply.get("error"));
            return "Error: The central server answered HTTP " + response.statusCode()
                    + (message.isEmpty() ? "." : ": " + message);
        }
        String answer = text(reply, "answer");
        if (answer.isEmpty()) {
            return "Error: The central server sent no answer.";
        }
        return answer + sources(reply.get("sources"));
    }

    private static String sources(JsonElement sources) {
        if (sources == null || !sources.isJsonArray() || sources.getAsJsonArray().isEmpty()) {
            return "";
        }
        StringBuilder text = new StringBuilder("\n\nSources:");
        for (JsonElement source : sources.getAsJsonArray()) {
            if (source.isJsonObject()) {
                JsonObject entry = source.getAsJsonObject();
                String ref = text(entry, "ref");
                text.append("\n- [").append(text(entry, "type")).append("] ").append(text(entry, "title"))
                        .append(ref.isEmpty() ? "" : " (" + ref + ")");
            }
        }
        return text.toString();
    }

    private static JsonObject parse(String body) {
        try {
            JsonElement parsed = JsonParser.parseString(body);
            return parsed.isJsonObject() ? parsed.getAsJsonObject() : new JsonObject();
        } catch (JsonParseException e) {
            return new JsonObject();
        }
    }

    private static String errorMessage(JsonElement error) {
        if (error == null || error.isJsonNull()) {
            return "";
        }
        return error.isJsonObject() ? text(error.getAsJsonObject(), "message") : error.getAsString();
    }

    private static String text(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }
}
