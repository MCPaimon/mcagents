package io.github.mcpaimon.mcagents.common.central;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * The HTTP side of {@link MCAgentsAPI}: where the central server lives, how a
 * request to its {@code /api/mcagents} routes is authenticated, and how a
 * response is checked and parsed.
 *
 * <p>The backend itself only says which route each storage operation uses and
 * which row it expects back; {@link CentralRows} maps those rows.</p>
 */
final class CentralHttp {

    /**
     * The base URL of the remote API server, without a trailing slash (e.g. {@code http://localhost:3000}).
     */
    private final String baseUrl;

    /**
     * The Bearer token used to authenticate against the remote API server.
     */
    private final String apiToken;

    /**
     * How long one request may take before it fails.
     */
    private final Duration timeout;

    /**
     * The HTTP client used to issue requests.
     */
    private final HttpClient httpClient;

    /**
     * JSON serializer/deserializer.
     */
    private final Gson gson;

    /**
     * Builds the HTTP side of the central backend.
     *
     * @param baseUrl        The base URL of the remote API server (a trailing slash is stripped automatically).
     * @param apiToken       The Bearer token used to authenticate requests.
     * @param timeoutSeconds How long one request may take; zero or less falls back to 120 seconds.
     */
    CentralHttp(String baseUrl, String apiToken, int timeoutSeconds) {
        if (baseUrl != null && baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        this.baseUrl = baseUrl;
        this.apiToken = apiToken == null ? "" : apiToken;
        this.timeout = Duration.ofSeconds(timeoutSeconds > 0 ? timeoutSeconds : 120);
        this.httpClient = HttpClient.newBuilder().connectTimeout(this.timeout).build();
        this.gson = new Gson();
    }

    /**
     * Builds the absolute endpoint URL for an agents resource path.
     *
     * @param path The path relative to {@code /api/mcagents}, starting with a slash.
     * @return The fully qualified URL.
     */
    String endpoint(String path) {
        return baseUrl + "/api/mcagents" + path;
    }

    /**
     * URL-encodes a query parameter value.
     *
     * @param value The raw value.
     * @return The encoded value.
     */
    String enc(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    /**
     * Issues an HTTP request and returns the parsed JSON response body.
     *
     * @param method The HTTP method.
     * @param url    The absolute URL.
     * @param body   The JSON request body, or {@code null} for methods without a body.
     * @return The HTTP response with its raw string body.
     */
    HttpResponse<String> send(String method, String url, JsonObject body) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiToken);

            if (body == null) {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            } else {
                builder.method(method, HttpRequest.BodyPublishers.ofString(gson.toJson(body), StandardCharsets.UTF_8));
            }

            return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            throw new RuntimeException("Failed to reach AI API server: " + e.getMessage(), e);
        }
    }

    /**
     * Parses a response body into a JSON object, throwing if the status code indicates an error.
     *
     * @param response The HTTP response.
     * @return The parsed JSON object.
     */
    JsonObject expectObject(HttpResponse<String> response) {
        if (response.statusCode() >= 400) {
            throw new RuntimeException("AI API server returned HTTP " + response.statusCode() + " | Body: " + response.body());
        }
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }

    /**
     * Fails when the status code indicates an error, for calls whose answer
     * carries nothing to read.
     *
     * @param response The HTTP response.
     */
    void expectOk(HttpResponse<String> response) {
        if (response.statusCode() >= 400) {
            throw new RuntimeException("AI API server returned HTTP " + response.statusCode() + " | Body: " + response.body());
        }
    }

    /**
     * Parses a response body into a list, throwing if the status code indicates an error.
     *
     * @param response The HTTP response.
     * @param mapper   Maps each element of the JSON array.
     * @param <T>      The element type.
     * @return The mapped elements, in the server's order.
     */
    <T> List<T> expectList(HttpResponse<String> response, Function<JsonObject, T> mapper) {
        expectOk(response);
        List<T> items = new ArrayList<>();
        JsonArray array = JsonParser.parseString(response.body()).getAsJsonArray();
        for (JsonElement e : array) items.add(mapper.apply(e.getAsJsonObject()));
        return items;
    }

    /**
     * Parses a response body into an optional value: a 404 is empty, any
     * other error throws.
     *
     * @param response The HTTP response.
     * @param mapper   Maps the JSON object.
     * @param <T>      The value type.
     * @return The mapped value, or empty on a 404.
     */
    <T> Optional<T> expectOptional(HttpResponse<String> response, Function<JsonObject, T> mapper) {
        if (response.statusCode() == 404) return Optional.empty();
        return Optional.of(mapper.apply(expectObject(response)));
    }
}
