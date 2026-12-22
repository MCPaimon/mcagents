package io.github.mcpaimon.mcagents.common.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.function.Function;

/** Sends chat completions calls, tries again when the API is unavailable and explains a refusal. */
final class OpenRouterTransport {

    private static final int MAX_ATTEMPTS = 3;
    private static final long BACKOFF_MILLIS = 300L;
    private static final int MAX_ERROR_LENGTH = 300;

    private final HttpClient client = HttpClient.newHttpClient();

    /** A refusal that trying again would not change. Its message is written for the user. */
    private static final class RefusedException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        RefusedException(String message) {
            super(message);
        }
    }

    /**
     * Sends one call and reads its reply, up to three times.
     *
     * @param access  Where the call goes and the key it spends.
     * @param body    The JSON body.
     * @param failure What failed, for the error after the last attempt.
     * @param reader  Reads the reply; an exception from it counts as a failed attempt.
     * @param <T>     The result type.
     * @return The result.
     */
    <T> T send(ModelAccess access, String body, String failure, Function<ChatResponse, T> reader) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(access.url() + "/chat/completions"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + access.key())
                .header("HTTP-Referer", "https://github.com/MCPaimon")
                .header("X-Title", "MCAgents")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        for (int attempt = 1; ; attempt++) {
            try {
                return reader.apply(attempt(request));
            } catch (RefusedException e) {
                throw e;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(failure + ": interrupted", e);
            } catch (IOException | RuntimeException e) {
                if (attempt == MAX_ATTEMPTS) {
                    throw new IllegalStateException(failure + " after " + MAX_ATTEMPTS + " attempts: " + e.getMessage());
                }
                pause(attempt);
            }
        }
    }

    private ChatResponse attempt(HttpRequest request) throws IOException, InterruptedException {
        HttpResponse<String> response = this.client.send(request, HttpResponse.BodyHandlers.ofString());
        int status = response.statusCode();
        String body = response.body();
        if (status == 401 || status == 403) {
            throw new RefusedException(authError(status, body));
        }
        if (status >= 400 && status < 500) {
            throw new RefusedException("The AI provider rejected the request (HTTP " + status + "): " + providerError(body));
        }
        if (status >= 500) {
            throw new IllegalStateException("The AI provider is unavailable (HTTP " + status + "): " + providerError(body));
        }
        JsonElement reply = JsonParser.parseString(jsonPart(body));
        if (!reply.isJsonObject()) {
            throw new IllegalStateException("Invalid response format (not JSON object) | Raw Response: " + body);
        }
        if (reply.getAsJsonObject().has("error")) {
            throw new IllegalStateException("The AI provider reported an error: " + providerError(body));
        }
        return new ChatResponse(reply.getAsJsonObject());
    }

    private static void pause(int attempt) {
        try {
            Thread.sleep(BACKOFF_MILLIS * attempt);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String authError(int status, String body) {
        String detail = providerError(body);
        return "Authentication failed (HTTP " + status + "): the AI provider rejected the API token"
                + (detail.isBlank() ? "" : " (\"" + detail + "\")")
                + ". The key is missing, invalid, or expired. Set a valid one with"
                + " '/agents token set <openrouter api key>', or update 'agents.token' in config.yml"
                + " for anything running as the server.";
    }

    /** Finds the message in an error reply, or falls back on the start of the raw text. */
    private static String providerError(String body) {
        try {
            JsonElement parsed = JsonParser.parseString(jsonPart(body));
            if (parsed.isJsonObject() && parsed.getAsJsonObject().get("error") instanceof JsonElement error) {
                if (error instanceof JsonObject details && details.has("message")) {
                    return details.get("message").getAsString();
                }
                if (error.isJsonPrimitive()) {
                    return error.getAsString();
                }
            }
        } catch (JsonParseException ignored) {
            // Not JSON: the raw text below is all there is.
        }
        String text = body.strip();
        return text.length() > MAX_ERROR_LENGTH ? text.substring(0, MAX_ERROR_LENGTH) + "…" : text;
    }

    /** Drops what a gateway writes before the JSON, such as keep-alive comments. */
    private static String jsonPart(String body) {
        int start = body.indexOf('{');
        return start > 0 ? body.substring(start) : body;
    }
}
