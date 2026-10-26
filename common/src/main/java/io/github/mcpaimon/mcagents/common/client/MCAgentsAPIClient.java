package io.github.mcpaimon.mcagents.common.client;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;

/**
 * Universal Pure Java HTTP Client.
 * Uses the OpenAI standard JSON schema but fetches the API URL dynamically from the AIPlatform database.
 */
public class MCAgentsAPIClient implements MCAgentsProvider.IAIWorkflowClient {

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
     * The JSON codec used to build request bodies and read responses.
     */
    private final Gson gson;


    /**
     * Constructs a client with a fresh connection pool.
     *
     * <p>The target URL is not fixed here: it is read from the
     * {@code AIPlatform} of each call, so one client serves every configured
     * platform.</p>
     */
    public MCAgentsAPIClient() {
        this.httpClient = HttpClient.newBuilder().build();
        this.gson = new Gson();
    }

    /** Signals an error that retrying cannot fix (e.g. auth/config 4xx), so the retry loop stops immediately. */
    private static class NonRetryableApiException extends RuntimeException {
        NonRetryableApiException(String message) {
            super(message);
        }
    }

    /**
     * Extracts the human readable error message from an OpenAI-compatible error body
     * (<code>{"error":{"message":"..."}}</code>), falling back to a trimmed raw body.
     */
    private static String extractProviderError(String body) {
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
    private static String authErrorMessage(int status, String body) {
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
    private String formatUrl(String url) {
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

    /**
     * Runs an AI call attempt, retrying on transient failures (network errors, 5xx, and
     * truncated/malformed JSON bodies) which are the common cause of intermittent parse errors.
     * 4xx responses are surfaced immediately since retrying cannot fix them.
     */
    private <T> T withRetry(String context, Callable<T> attempt) {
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
    private JsonObject sendForJsonObject(HttpRequest request) throws Exception {
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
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

    /** Strips any non-JSON prefix (such as SSE keep-alive comment lines) preceding the JSON object body. */
    private static String extractJsonObject(String body) {
        if (body == null) return "";
        int start = body.indexOf('{');
        return start > 0 ? body.substring(start) : body;
    }

    /**
     * Whether the model needs an explicit {@code cache_control} breakpoint to reuse a cached prompt
     * prefix (Anthropic Claude and Google Gemini on OpenRouter). Providers with automatic caching
     * (OpenAI, DeepSeek, Grok, Groq, and others) reuse identical prefixes with no extra fields, so
     * they need no change here.
     */
    private static boolean supportsExplicitCaching(String modelId) {
        if (modelId == null) return false;
        String m = modelId.toLowerCase();
        return m.contains("claude") || m.contains("anthropic") || m.contains("gemini");
    }

    /**
     * Adds the system message to the request. For models that support explicit prompt caching the
     * system content is sent as a content part carrying a {@code cache_control} breakpoint, so the
     * repeated workflow calls (category selection, tool selection, tool decision) can reuse the
     * cached prefix. Below a provider's minimum cacheable size the breakpoint is ignored, so this
     * is always safe; other models receive the plain string content unchanged.
     */
    private void addSystemMessage(JsonArray messages, String content, String modelId) {
        JsonObject systemMsg = new JsonObject();
        systemMsg.addProperty("role", "system");
        if (supportsExplicitCaching(modelId)) {
            JsonObject textPart = new JsonObject();
            textPart.addProperty("type", "text");
            textPart.addProperty("text", content);
            JsonObject cacheControl = new JsonObject();
            cacheControl.addProperty("type", "ephemeral");
            textPart.add("cache_control", cacheControl);
            JsonArray contentArr = new JsonArray();
            contentArr.add(textPart);
            systemMsg.add("content", contentArr);
        } else {
            systemMsg.addProperty("content", content);
        }
        messages.add(systemMsg);
    }

    /**
     * Adds one conversation turn to the request. When {@code cacheBreakpoint} is set the content
     * is sent as a content part carrying a {@code cache_control} marker, telling OpenRouter to
     * cache the entire message prefix up to this turn. Placing the breakpoint on the last prior
     * turn lets every follow-up request reuse the previous turn's cached prefix, since the older
     * conversation never changes.
     */
    private static void addChatTurn(JsonArray messages, MCAgentsProvider.ChatMessage turn, boolean cacheBreakpoint) {
        JsonObject messageObj = new JsonObject();
        messageObj.addProperty("role", turn.role());
        if (cacheBreakpoint) {
            JsonObject textPart = new JsonObject();
            textPart.addProperty("type", "text");
            textPart.addProperty("text", turn.content());
            JsonObject cacheControl = new JsonObject();
            cacheControl.addProperty("type", "ephemeral");
            textPart.add("cache_control", cacheControl);
            JsonArray contentArr = new JsonArray();
            contentArr.add(textPart);
            messageObj.add("content", contentArr);
        } else {
            messageObj.addProperty("content", turn.content());
        }
        messages.add(messageObj);
    }

    /** Reads the prompt/completion/total token counts from a response's {@code usage} object. */
    private static int[] readUsage(JsonObject jsonResponse) {
        int promptTokens = 0, completionTokens = 0, totalTokens = 0;
        if (jsonResponse.has("usage") && jsonResponse.get("usage").isJsonObject()) {
            JsonObject usage = jsonResponse.getAsJsonObject("usage");
            promptTokens = usage.has("prompt_tokens") ? usage.get("prompt_tokens").getAsInt() : 0;
            completionTokens = usage.has("completion_tokens") ? usage.get("completion_tokens").getAsInt() : 0;
            totalTokens = usage.has("total_tokens") ? usage.get("total_tokens").getAsInt() : 0;
        }
        return new int[]{promptTokens, completionTokens, totalTokens};
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<MCAgentsProvider.AIWorkflowResult<List<String>>> decideCategories(AIPlatform platform, String modelId, AIAccount account, String prompt, Map<String, String> categories) {
        if (categories == null || categories.isEmpty()) {
            return CompletableFuture.completedFuture(new MCAgentsProvider.AIWorkflowResult<>(Collections.emptyList(), 0, 0, 0));
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                JsonObject requestBody = new JsonObject();
                requestBody.addProperty("model", modelId);

                JsonArray messages = new JsonArray();
                addSystemMessage(messages, "You are an AI assistant. Your task is to review the user prompt and the available tool categories, then select ALL relevant category IDs in a single call to handle the user's request. You MUST use the 'select_categories' tool.", modelId);

                JsonObject userMsg = new JsonObject();
                userMsg.addProperty("role", "user");
                StringBuilder contentBuilder = new StringBuilder("Available Categories:\n");
                categories.forEach((id, desc) -> contentBuilder.append("- ").append(id).append(": ").append(desc).append("\n"));
                contentBuilder.append("\nUser Prompt: ").append(prompt);
                userMsg.addProperty("content", contentBuilder.toString());
                messages.add(userMsg);

                requestBody.add("messages", messages);

                // Inject a forced tool call to guarantee strict JSON array output
                JsonArray toolsArray = new JsonArray();
                JsonObject toolObj = new JsonObject();
                toolObj.addProperty("type", "function");
                
                JsonObject functionObj = new JsonObject();
                functionObj.addProperty("name", "select_categories");
                functionObj.addProperty("description", "Selects the appropriate categories needed.");
                functionObj.add("parameters", JsonParser.parseString("{ \"type\": \"object\", \"properties\": { \"categories\": { \"type\": \"array\", \"items\": { \"type\": \"string\" } } }, \"required\": [\"categories\"] }"));
                toolObj.add("function", functionObj);
                toolsArray.add(toolObj);

                requestBody.add("tools", toolsArray);

                // Force the AI to use the specific tool
                JsonObject toolChoice = new JsonObject();
                toolChoice.addProperty("type", "function");
                JsonObject toolChoiceFunc = new JsonObject();
                toolChoiceFunc.addProperty("name", "select_categories");
                toolChoice.add("function", toolChoiceFunc);
                requestBody.add("tool_choice", toolChoice);

                String targetUrl = formatUrl(platform.url());

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(targetUrl))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + account.token())
                        .header("HTTP-Referer", HTTP_REFERER)
                        .header("X-Title", X_TITLE)
                        .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(requestBody), StandardCharsets.UTF_8))
                        .build();

                return withRetry("Failed to call AI to decide categories", () -> {
                    JsonObject jsonResponse = sendForJsonObject(request);

                    int promptTokens = 0, completionTokens = 0, totalTokens = 0;
                    if (jsonResponse.has("usage")) {
                        JsonObject usage = jsonResponse.getAsJsonObject("usage");
                        promptTokens = usage.has("prompt_tokens") ? usage.get("prompt_tokens").getAsInt() : 0;
                        completionTokens = usage.has("completion_tokens") ? usage.get("completion_tokens").getAsInt() : 0;
                        totalTokens = usage.has("total_tokens") ? usage.get("total_tokens").getAsInt() : 0;
                    }

                    List<String> selectedCategories = new ArrayList<>();

                    if (jsonResponse.has("choices")) {
                        JsonArray choices = jsonResponse.getAsJsonArray("choices");
                        if (!choices.isEmpty() && choices.get(0).isJsonObject()) {
                            JsonObject messageObj = choices.get(0).getAsJsonObject().getAsJsonObject("message");
                            if (messageObj != null && messageObj.has("tool_calls") && !messageObj.get("tool_calls").isJsonNull()) {
                                JsonArray toolCalls = messageObj.getAsJsonArray("tool_calls");
                                for (JsonElement callElement : toolCalls) {
                                    JsonObject functionCall = callElement.getAsJsonObject().getAsJsonObject("function");
                                    if ("select_categories".equals(functionCall.get("name").getAsString())) {
                                        String argumentsStr = functionCall.get("arguments").getAsString();
                                        JsonObject argsObj = JsonParser.parseString(argumentsStr).getAsJsonObject();
                                        if (argsObj.has("categories") && argsObj.get("categories").isJsonArray()) {
                                            for (JsonElement catElem : argsObj.getAsJsonArray("categories")) {
                                                selectedCategories.add(catElem.getAsString());
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    return new MCAgentsProvider.AIWorkflowResult<>(selectedCategories, promptTokens, completionTokens, totalTokens);
                });
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException("Failed to call AI to decide categories: " + e.getMessage(), e);
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<MCAgentsProvider.AIWorkflowResult<List<String>>> selectTools(AIPlatform platform, String modelId, AIAccount account, String prompt, List<AITool> tools) {
        if (tools == null || tools.isEmpty()) {
            return CompletableFuture.completedFuture(new MCAgentsProvider.AIWorkflowResult<>(Collections.emptyList(), 0, 0, 0));
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                JsonObject requestBody = new JsonObject();
                requestBody.addProperty("model", modelId);

                JsonArray messages = new JsonArray();
                addSystemMessage(messages, "You are an AI assistant. Review the user prompt and the available tools, of which only the names and descriptions are shown (no parameter schemas). Select the names of every tool needed to fulfil the request. You MUST use the 'select_tools' tool.", modelId);

                JsonObject userMsg = new JsonObject();
                userMsg.addProperty("role", "user");
                StringBuilder contentBuilder = new StringBuilder("Available Tools:\n");
                for (AITool tool : tools) {
                    contentBuilder.append("- ").append(tool.getName()).append(": ").append(tool.getDescription()).append("\n");
                }
                contentBuilder.append("\nUser Prompt: ").append(prompt);
                userMsg.addProperty("content", contentBuilder.toString());
                messages.add(userMsg);

                requestBody.add("messages", messages);

                // Force a select_tools call so the model returns a strict array of tool names.
                JsonArray toolsArray = new JsonArray();
                JsonObject toolObj = new JsonObject();
                toolObj.addProperty("type", "function");

                JsonObject functionObj = new JsonObject();
                functionObj.addProperty("name", "select_tools");
                functionObj.addProperty("description", "Selects the names of the tools needed to answer the prompt.");
                functionObj.add("parameters", JsonParser.parseString("{ \"type\": \"object\", \"properties\": { \"tools\": { \"type\": \"array\", \"items\": { \"type\": \"string\" } } }, \"required\": [\"tools\"] }"));
                toolObj.add("function", functionObj);
                toolsArray.add(toolObj);

                requestBody.add("tools", toolsArray);

                JsonObject toolChoice = new JsonObject();
                toolChoice.addProperty("type", "function");
                JsonObject toolChoiceFunc = new JsonObject();
                toolChoiceFunc.addProperty("name", "select_tools");
                toolChoice.add("function", toolChoiceFunc);
                requestBody.add("tool_choice", toolChoice);

                String targetUrl = formatUrl(platform.url());

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(targetUrl))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + account.token())
                        .header("HTTP-Referer", HTTP_REFERER)
                        .header("X-Title", X_TITLE)
                        .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(requestBody), StandardCharsets.UTF_8))
                        .build();

                return withRetry("Failed to call AI to select tools", () -> {
                    JsonObject jsonResponse = sendForJsonObject(request);
                    int[] usage = readUsage(jsonResponse);

                    List<String> selectedTools = new ArrayList<>();
                    if (jsonResponse.has("choices")) {
                        JsonArray choices = jsonResponse.getAsJsonArray("choices");
                        if (!choices.isEmpty() && choices.get(0).isJsonObject()) {
                            JsonObject messageObj = choices.get(0).getAsJsonObject().getAsJsonObject("message");
                            if (messageObj != null && messageObj.has("tool_calls") && !messageObj.get("tool_calls").isJsonNull()) {
                                JsonArray toolCalls = messageObj.getAsJsonArray("tool_calls");
                                for (JsonElement callElement : toolCalls) {
                                    JsonObject functionCall = callElement.getAsJsonObject().getAsJsonObject("function");
                                    if ("select_tools".equals(functionCall.get("name").getAsString())) {
                                        String argumentsStr = functionCall.get("arguments").getAsString();
                                        JsonObject argsObj = JsonParser.parseString(argumentsStr).getAsJsonObject();
                                        if (argsObj.has("tools") && argsObj.get("tools").isJsonArray()) {
                                            for (JsonElement toolElem : argsObj.getAsJsonArray("tools")) {
                                                selectedTools.add(toolElem.getAsString());
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    return new MCAgentsProvider.AIWorkflowResult<>(selectedTools, usage[0], usage[1], usage[2]);
                });
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException("Failed to call AI to select tools: " + e.getMessage(), e);
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<MCAgentsProvider.AIWorkflowResult<List<MCAgentsProvider.ToolCall>>> decideTools(AIPlatform platform, String modelId, AIAccount account, String prompt, List<AITool> tools) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                JsonObject requestBody = new JsonObject();
                requestBody.addProperty("model", modelId);

                JsonArray messages = new JsonArray();

                addSystemMessage(messages, "You are a Minecraft AI assistant. CRITICAL INSTRUCTION: If the user asks for multiple distinct pieces of information (e.g., name AND UUID, or date AND time), you MUST invoke ALL necessary tools simultaneously in parallel. Do not wait for one tool's response to call another.", modelId);

                JsonObject userMsg = new JsonObject();
                userMsg.addProperty("role", "user");
                userMsg.addProperty("content", prompt);
                messages.add(userMsg);
                requestBody.add("messages", messages);

                if (tools != null && !tools.isEmpty()) {
                    JsonArray toolsArray = new JsonArray();
                    for (AITool tool : tools) {
                        JsonObject toolObj = new JsonObject();
                        toolObj.addProperty("type", "function");
                        
                        JsonObject functionObj = new JsonObject();
                        functionObj.addProperty("name", tool.getName());
                        functionObj.addProperty("description", tool.getDescription());
                        functionObj.add("parameters", JsonParser.parseString(tool.getParametersJsonSchema()));
                        
                        toolObj.add("function", functionObj);
                        toolsArray.add(toolObj);
                    }
                    requestBody.add("tools", toolsArray);
                    requestBody.addProperty("tool_choice", "auto");
                }

                String targetUrl = formatUrl(platform.url());

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(targetUrl))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + account.token())
                        .header("HTTP-Referer", HTTP_REFERER)
                        .header("X-Title", X_TITLE)
                        .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(requestBody), StandardCharsets.UTF_8))
                        .build();

                return withRetry("Failed to call AI to decide tools", () -> {
                    JsonObject jsonResponse = sendForJsonObject(request);

                    int promptTokens = 0, completionTokens = 0, totalTokens = 0;
                    if (jsonResponse.has("usage")) {
                        JsonObject usage = jsonResponse.getAsJsonObject("usage");
                        promptTokens = usage.has("prompt_tokens") ? usage.get("prompt_tokens").getAsInt() : 0;
                        completionTokens = usage.has("completion_tokens") ? usage.get("completion_tokens").getAsInt() : 0;
                        totalTokens = usage.has("total_tokens") ? usage.get("total_tokens").getAsInt() : 0;
                    }

                    List<MCAgentsProvider.ToolCall> toolCallsList = new ArrayList<>();

                    if (jsonResponse.has("choices")) {
                        JsonArray choices = jsonResponse.getAsJsonArray("choices");
                        if (!choices.isEmpty() && choices.get(0).isJsonObject()) {
                            JsonObject messageObj = choices.get(0).getAsJsonObject().getAsJsonObject("message");

                            if (messageObj != null && messageObj.has("tool_calls") && !messageObj.get("tool_calls").isJsonNull()) {
                                JsonArray toolCalls = messageObj.getAsJsonArray("tool_calls");
                                for (JsonElement callElement : toolCalls) {
                                    JsonObject functionCall = callElement.getAsJsonObject().getAsJsonObject("function");
                                    String name = functionCall.get("name").getAsString();
                                    String argumentsStr = functionCall.get("arguments").getAsString();

                                    if (argumentsStr == null || argumentsStr.isBlank()) {
                                        argumentsStr = "{}";
                                    }

                                    Map<String, Object> args = gson.fromJson(argumentsStr, new TypeToken<Map<String, Object>>(){}.getType());
                                    toolCallsList.add(new MCAgentsProvider.ToolCall(name, args));
                                }
                            }
                        }
                    }
                    return new MCAgentsProvider.AIWorkflowResult<>(toolCallsList, promptTokens, completionTokens, totalTokens);
                });
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException("Failed to call AI to decide tools: " + e.getMessage(), e);
            }
        });
    }

    /**
     * Continues a multi-turn conversation by sending the full turn history as an OpenAI-style
     * message list. The system message and the prior turns form a stable, append-only prefix,
     * which is exactly what OpenRouter's prompt cache reuses: models with automatic caching
     * (OpenAI, DeepSeek, Grok, and others) match the identical prefix on their own, while models
     * needing explicit breakpoints (Anthropic Claude, Google Gemini) get {@code cache_control}
     * markers on the system message and on the last prior turn.
     */
    @Override
    public CompletableFuture<MCAgentsProvider.AIResponse> continueChat(AIPlatform platform, String modelId, AIAccount account, List<MCAgentsProvider.ChatMessage> history, String message) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                JsonObject requestBody = new JsonObject();
                requestBody.addProperty("model", modelId);

                JsonArray messages = new JsonArray();
                addSystemMessage(messages, "You are a helpful Minecraft AI assistant in an ongoing conversation. Use the previous messages as context and answer naturally and concisely.", modelId);

                if (history != null) {
                    for (int i = 0; i < history.size(); i++) {
                        boolean lastPriorTurn = (i == history.size() - 1);
                        addChatTurn(messages, history.get(i), lastPriorTurn && supportsExplicitCaching(modelId));
                    }
                }

                JsonObject userMsg = new JsonObject();
                userMsg.addProperty("role", "user");
                userMsg.addProperty("content", message);
                messages.add(userMsg);

                requestBody.add("messages", messages);

                String targetUrl = formatUrl(platform.url());

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(targetUrl))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + account.token())
                        .header("HTTP-Referer", HTTP_REFERER)
                        .header("X-Title", X_TITLE)
                        .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(requestBody), StandardCharsets.UTF_8))
                        .build();

                return withRetry("Failed to continue the AI chat", () -> {
                    JsonObject jsonResponse = sendForJsonObject(request);
                    int[] usage = readUsage(jsonResponse);

                    if (jsonResponse.has("choices")) {
                        JsonArray choices = jsonResponse.getAsJsonArray("choices");
                        if (!choices.isEmpty() && choices.get(0).isJsonObject()) {
                            JsonObject messageObj = choices.get(0).getAsJsonObject().getAsJsonObject("message");
                            if (messageObj != null && messageObj.has("content") && !messageObj.get("content").isJsonNull()) {
                                return new MCAgentsProvider.AIResponse(messageObj.get("content").getAsString(), usage[0], usage[1], usage[2]);
                            }
                        }
                    }
                    throw new RuntimeException("Unexpected response format from AI (no message content in choices).");
                });
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException("Failed to continue the AI chat: " + e.getMessage(), e);
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<MCAgentsProvider.AIResponse> generateFinalSummary(AIPlatform platform, String modelId, AIAccount account, String originalPrompt, String toolResults) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                JsonObject requestBody = new JsonObject();
                requestBody.addProperty("model", modelId);

                JsonArray messages = new JsonArray();

                addSystemMessage(messages, "You are a helpful Minecraft AI assistant. Answer the user based on the tool results provided. Keep it concise and natural.\n\n[System Tool Results]:\n" + toolResults, modelId);

                JsonObject userMsg = new JsonObject();
                userMsg.addProperty("role", "user");
                userMsg.addProperty("content", originalPrompt);
                messages.add(userMsg);

                requestBody.add("messages", messages);

                String targetUrl = formatUrl(platform.url());

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(targetUrl))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + account.token())
                        .header("HTTP-Referer", HTTP_REFERER)
                        .header("X-Title", X_TITLE)
                        .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(requestBody), StandardCharsets.UTF_8))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

                int statusCode = response.statusCode();
                if (statusCode == 401 || statusCode == 403) {
                    return new MCAgentsProvider.AIResponse(authErrorMessage(statusCode, response.body()), 0, 0, 0);
                }
                if (statusCode >= 400) {
                    return new MCAgentsProvider.AIResponse("API Error (HTTP " + statusCode + "): " + extractProviderError(response.body()), 0, 0, 0);
                }

                JsonElement parsedElement = JsonParser.parseString(response.body());
                if (!parsedElement.isJsonObject()) {
                    return new MCAgentsProvider.AIResponse("Error parsing AI response. Not a JSON object. Raw Response: " + response.body(), 0, 0, 0);
                }

                JsonObject jsonResponse = parsedElement.getAsJsonObject();
                
                int promptTokens = 0;
                int completionTokens = 0;
                int totalTokens = 0;
                
                if (jsonResponse.has("usage")) {
                    JsonObject usage = jsonResponse.getAsJsonObject("usage");
                    promptTokens = usage.has("prompt_tokens") ? usage.get("prompt_tokens").getAsInt() : 0;
                    completionTokens = usage.has("completion_tokens") ? usage.get("completion_tokens").getAsInt() : 0;
                    totalTokens = usage.has("total_tokens") ? usage.get("total_tokens").getAsInt() : 0;
                }

                if (jsonResponse.has("choices")) {
                    JsonArray choices = jsonResponse.getAsJsonArray("choices");
                    if (!choices.isEmpty() && choices.get(0).isJsonObject()) {
                        JsonObject messageObj = choices.get(0).getAsJsonObject().getAsJsonObject("message");
                        if (messageObj != null && messageObj.has("content") && !messageObj.get("content").isJsonNull()) {
                            return new MCAgentsProvider.AIResponse(messageObj.get("content").getAsString(), promptTokens, completionTokens, totalTokens);
                        }
                    }
                }
                
                if (jsonResponse.has("error")) {
                    return new MCAgentsProvider.AIResponse("API Error: " + jsonResponse.getAsJsonObject("error").get("message").getAsString(), 0, 0, 0);
                }
                
                return new MCAgentsProvider.AIResponse("Error: Unexpected response format from AI. Raw: " + response.body(), 0, 0, 0);
            } catch (Exception e) {
                throw new RuntimeException("Failed to generate final summary: " + e.getMessage(), e);
            }
        });
    }
}
