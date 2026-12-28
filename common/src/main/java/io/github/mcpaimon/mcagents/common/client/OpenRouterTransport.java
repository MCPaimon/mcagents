package io.github.mcpaimon.mcagents.common.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.mcengine.mclibs.common.http.HttpDeadline;
import io.github.mcpaimon.mcagents.common.Workers;
import io.github.mcpaimon.mcagents.common.account.ApiKeys;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.Supplier;

/** Sends chat completions calls, tries again when the API is unavailable and explains a refusal. */
final class OpenRouterTransport {

    private static final int MAX_ATTEMPTS = 3;
    private static final long BACKOFF_MILLIS = 300L;
    private static final int MAX_ERROR_LENGTH = 300;

    private static final Duration ANSWER_LIMIT = Duration.ofSeconds(120);
    /** The largest answer read into memory. */
    private static final long MAX_ANSWER_BYTES = 16L * 1024 * 1024;

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    /** A refusal that trying again would not change. Its message is written for the user. */
    private static class RefusedException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        RefusedException(String message) {
            super(message);
        }
    }

    /** A refusal of the key, which another key would change. */
    private static final class RefusedKeyException extends RefusedException {

        private static final long serialVersionUID = 1L;

        RefusedKeyException(String message) {
            super(message);
        }
    }

    /**
     * Sends one call and reads its reply, up to three times. When the API refuses the key, the key is
     * read again, and a new one gets one more call. It returns at once and waits on no thread.
     *
     * @param access  Where the call goes and the key it spends.
     * @param body    Writes the JSON body.
     * @param failure What failed, for the error after the last attempt.
     * @param reader  Reads the reply; an exception from it counts as a failed attempt.
     * @param <T>     The result type.
     * @return A future holding the result, completed on a thread of MCAgents.
     */
    <T> CompletableFuture<T> send(ModelAccess access, Supplier<String> body, String failure, Function<ChatResponse, T> reader) {
        return start(access, body, failure, reader).exceptionallyCompose(error -> {
            Throwable cause = error instanceof CompletionException ? error.getCause() : error;
            return !(cause instanceof RefusedKeyException) ? CompletableFuture.failedFuture(cause)
                    : access.recheck().get().thenCompose(key -> key.isBlank() || key.equals(access.key())
                            ? CompletableFuture.failedFuture(cause) : start(access.withKey(key), body, failure, reader));
        });
    }

    private <T> CompletableFuture<T> start(ModelAccess access, Supplier<String> body, String failure, Function<ChatResponse, T> reader) {
        return CompletableFuture.supplyAsync(() -> attempt(request(access, body.get()), failure, reader, 1), Workers.POOL)
                .thenCompose(Function.identity());
    }

    private static HttpRequest request(ModelAccess access, String body) {
        if (!ApiKeys.isUsable(access.key())) {
            throw new RefusedException("The API key holds a space or a character that no key has. Set it again.");
        }
        return HttpRequest.newBuilder(URI.create(access.url() + "/chat/completions"))
                .timeout(ANSWER_LIMIT)
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + access.key())
                .header("HTTP-Referer", "https://github.com/MCPaimon")
                .header("X-Title", "MCAgents")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    private <T> CompletableFuture<T> attempt(HttpRequest request, String failure, Function<ChatResponse, T> reader, int attempt) {
        return HttpDeadline.within(this.client.sendAsync(request, HttpResponse.BodyHandlers.limiting(
                        HttpResponse.BodyHandlers.ofString(), MAX_ANSWER_BYTES)), ANSWER_LIMIT)
                .thenApplyAsync(response -> reader.apply(read(response)), Workers.POOL)
                .exceptionallyComposeAsync(error -> {
                    Throwable cause = error instanceof CompletionException ? error.getCause() : error;
                    if (cause instanceof RefusedException) {
                        return CompletableFuture.failedFuture(cause);
                    }
                    if (cause instanceof TimeoutException || cause instanceof HttpTimeoutException) {
                        return CompletableFuture.failedFuture(new IllegalStateException(failure
                                + ": the AI provider did not answer within " + ANSWER_LIMIT.toSeconds() + " seconds."));
                    }
                    if (attempt == MAX_ATTEMPTS) {
                        return CompletableFuture.failedFuture(new IllegalStateException(
                                failure + " after " + MAX_ATTEMPTS + " attempts: " + cause.getMessage()));
                    }
                    return CompletableFuture.supplyAsync(() -> attempt(request, failure, reader, attempt + 1),
                            CompletableFuture.delayedExecutor(BACKOFF_MILLIS * attempt, TimeUnit.MILLISECONDS, Workers.POOL))
                            .thenCompose(Function.identity());
                }, Workers.POOL);
    }

    private static ChatResponse read(HttpResponse<String> response) {
        int status = response.statusCode();
        String body = response.body();
        if (status == 401 || status == 403) {
            throw new RefusedKeyException(authError(status, body));
        }
        if (status >= 400 && status < 500) {
            throw new RefusedException("The AI provider rejected the request (HTTP " + status + "): " + providerError(body));
        }
        if (status >= 500) {
            throw new IllegalStateException("The AI provider is unavailable (HTTP " + status + "): " + providerError(body));
        }
        JsonElement reply = JsonParser.parseString(jsonPart(body));
        if (!reply.isJsonObject()) {
            throw new IllegalStateException("Invalid response format (not JSON object) | Raw Response: " + providerError(body));
        }
        if (reply.getAsJsonObject().has("error")) {
            throw new IllegalStateException("The AI provider reported an error: " + providerError(body));
        }
        return new ChatResponse(reply.getAsJsonObject());
    }

    private static String authError(int status, String body) {
        String detail = providerError(body);
        return "Authentication failed (HTTP " + status + "): the AI provider rejected the API token"
                + (detail.isBlank() ? "" : " (\"" + detail + "\")")
                + ". The key is missing, invalid, or expired. Set a valid one with"
                + " '/agents token set'. An operator sets the key of the server, which operators use too.";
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
