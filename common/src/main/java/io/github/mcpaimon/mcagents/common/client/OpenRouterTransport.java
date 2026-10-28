package io.github.mcpaimon.mcagents.common.client;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Callable;

/**
 * The wire under {@link MCAgentsAPIClient}: builds the HTTP request for a chat
 * completions body, sends it, retries what is worth retrying, and turns a
 * provider's error body into a message a player can act on.
 *
 * <p>It knows nothing about what a request asks for. The client builds the body
 * with {@link ChatRequests} and reads the answer with {@link ChatResponses};
 * this class only moves the bytes and decides when a failure is final.</p>
 */
final class OpenRouterTransport {

    /** Maximum attempts for a single AI call before giving up. */
    private static final int MAX_RETRIES = 3;
    /** Base back-off (ms); the delay grows linearly per attempt. */
    private static final long RETRY_BACKOFF_MILLIS = 300L;
    /** Sent as {@code HTTP-Referer} so OpenRouter-style providers can attribute the traffic. */
    private static final String HTTP_REFERER = "https://github.com/MCPaimon";
    /** Sent as {@code X-Title} alongside the referer. */
    private static final String X_TITLE = "MCAgents";

    /**
     * The HTTP client every platform call is issued on. Shared across calls so
     * connections are pooled and reused.
     */
    private final HttpClient httpClient;

    /**
     * The JSON codec used to serialize request bodies.
     */
    private final Gson gson;

    /**
     * Builds a transport with a fresh connection pool.
     *
     * @param gson The JSON codec request bodies are serialized with.
     */
    OpenRouterTransport(Gson gson) {
        this.httpClient = HttpClient.newBuilder().build();
        this.gson = gson;
    }

    /** Signals an error that retrying cannot fix (e.g. auth/config 4xx), so the retry loop stops immediately. */
    static class NonRetryableApiException extends RuntimeException {
        NonRetryableApiException(String message) {
            super(message);
        }
    }

    /**
     * Builds the POST of one chat completions body to the platform, authorized
     * with the account's own token.
     *
     * @param platform The platform whose URL the request goes to.
     * @param account  The account whose token authorizes the request.
     * @param body     The request body.
     * @return The request, ready to send.
     */
    HttpRequest request(AIPlatform platform, AIAccount account, JsonObject body) {
        return HttpRequest.newBuilder()
                .uri(URI.create(formatUrl(platform.url())))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + account.token())
                .header("HTTP-Referer", HTTP_REFERER)
                .header("X-Title", X_TITLE)
                .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(body), StandardCharsets.UTF_8))
                .build();
    }

    /**
     * Sends a request once and returns the raw response, for the one caller
     * that reports failures in its answer rather than retrying them.
     *
     * @param request The request to send.
     * @return The response, whatever its status.
     * @throws Exception When the request could not be sent.
     */
    HttpResponse<String> send(HttpRequest request) throws Exception {
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /**
     * Runs an AI call attempt, retrying on transient failures (network errors, 5xx, and
     * truncated/malformed JSON bodies) which are the common cause of intermittent parse errors.
     * 4xx responses are surfaced immediately since retrying cannot fix them.
     */
    <T> T withRetry(String context, Callable<T> attempt) {
        RuntimeException lastError = null;
        for (int attemptNo = 1; attemptNo <= MAX_RETRIES; attemptNo++) {
            try {
                return attempt.call();
            } catch (NonRetryableApiException e) {
                // The message is already user facing and complete (e.g. an auth failure),
                // so surface it as-is instead of burying it behind the internal step name.
                throw new RuntimeException(e.getMessage(), e);
            } catch (Exception e) {
                lastError = new RuntimeException(e.getMessage(), e);
                if (attemptNo < MAX_RETRIES) {
                    try {
                        Thread.sleep(RETRY_BACKOFF_MILLIS * attemptNo);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
        throw new RuntimeException(context + " after " + MAX_RETRIES + " attempts: "
                + (lastError != null ? lastError.getMessage() : "unknown error"), lastError);
    }

    /**
     * Sends the request and parses the body into a JSON object. Tolerates gateway keep-alive noise
     * (e.g. OpenRouter's ": OPENROUTER PROCESSING" lines) prepended to non-streaming bodies, and
     * throws on truncated/malformed bodies so the caller's retry loop can re-issue the request.
     */
    JsonObject sendForJsonObject(HttpRequest request) throws Exception {
        HttpResponse<String> response = send(request);
        int status = response.statusCode();
        String body = response.body();

        if (status == 401 || status == 403) {
            throw new NonRetryableApiException(authErrorMessage(status, body));
        }
        if (status >= 400 && status < 500) {
            throw new NonRetryableApiException("The AI provider rejected the request (HTTP " + status + "): " + extractProviderError(body));
        }
        if (status >= 500) {
            throw new RuntimeException("The AI provider is unavailable (HTTP " + status + "): " + extractProviderError(body));
        }

        JsonElement parsed = JsonParser.parseString(extractJsonObject(body));
        if (!parsed.isJsonObject()) {
            throw new RuntimeException("Invalid response format (not JSON object) | Raw Response: " + body);
        }
        return parsed.getAsJsonObject();
    }

    /**
     * Extracts the human readable error message from an OpenAI-compatible error body
     * (<code>{"error":{"message":"..."}}</code>), falling back to a trimmed raw body.
     */
    static String extractProviderError(String body) {
        if (body == null || body.isBlank()) return "";
        try {
            JsonElement parsed = JsonParser.parseString(extractJsonObject(body));
            if (parsed.isJsonObject() && parsed.getAsJsonObject().has("error")) {
                JsonElement error = parsed.getAsJsonObject().get("error");
                if (error.isJsonObject() && error.getAsJsonObject().has("message")) {
                    return error.getAsJsonObject().get("message").getAsString();
                }
                if (error.isJsonPrimitive()) {
                    return error.getAsString();
                }
            }
        } catch (RuntimeException ignored) {
            // Body was not JSON; fall through to the raw text below.
        }
        String trimmed = body.strip();
        return trimmed.length() > 300 ? trimmed.substring(0, 300) + "…" : trimmed;
    }

    /**
     * Builds a clear, actionable message for an authentication failure (HTTP 401/403), where the
     * AI provider rejected the API token. This replaces the raw provider response (such as
     * OpenRouter's "User not found.") so players and operators know exactly what to do.
     */
    static String authErrorMessage(int status, String body) {
        String detail = extractProviderError(body);
        return "Authentication failed (HTTP " + status + "): the AI provider rejected the API token"
                + (detail.isBlank() ? "" : " (\"" + detail + "\")")
                + ". The key is missing, invalid, or expired. Set a valid one with"
                + " '/agents token <openrouter api key>', or update 'agents.token' in config.yml"
                + " for anything running as the server.";
    }

    /**
     * Helper method to ensure the URL has the correct endpoint path for OpenAI-compatible APIs.
     */
    private static String formatUrl(String url) {
        if (url == null || url.isBlank()) return url;
        if (!url.endsWith("/chat/completions") && !url.endsWith("/v1/completions")) {
            if (url.endsWith("/")) {
                return url + "chat/completions";
            } else {
                return url + "/chat/completions";
            }
        }
        return url;
    }

    /** Strips any non-JSON prefix (such as SSE keep-alive comment lines) preceding the JSON object body. */
    private static String extractJsonObject(String body) {
        if (body == null) return "";
        int start = body.indexOf('{');
        return start > 0 ? body.substring(start) : body;
    }
}
