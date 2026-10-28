package io.github.mcpaimon.mcagents.common.client;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Universal Pure Java HTTP Client.
 * Uses the OpenAI standard JSON schema but fetches the API URL dynamically from the AIPlatform database.
 *
 * <p>Each method is one stage of the workflow and says only what that stage
 * asks for: {@link ChatRequests} shapes the body, {@link OpenRouterTransport}
 * sends and retries it, and {@link ChatResponses} reads the answer.</p>
 */
public class MCAgentsAPIClient implements MCAgentsProvider.IAIWorkflowClient {

    /**
     * The JSON schema of the forced {@code select_categories} call.
     */
    private static final String CATEGORIES_SCHEMA = "{ \"type\": \"object\", \"properties\": { \"categories\": { \"type\": \"array\", \"items\": { \"type\": \"string\" } } }, \"required\": [\"categories\"] }";

    /**
     * The JSON schema of the forced {@code select_tools} call.
     */
    private static final String TOOLS_SCHEMA = "{ \"type\": \"object\", \"properties\": { \"tools\": { \"type\": \"array\", \"items\": { \"type\": \"string\" } } }, \"required\": [\"tools\"] }";

    /**
     * The JSON codec used to build request bodies and read responses.
     */
    private final Gson gson;

    /**
     * Sends every request, with retries and error mapping.
     */
    private final OpenRouterTransport transport;

    /**
     * Constructs a client with a fresh connection pool.
     *
     * <p>The target URL is not fixed here: it is read from the
     * {@code AIPlatform} of each call, so one client serves every configured
     * platform.</p>
     */
    public MCAgentsAPIClient() {
        this.gson = new Gson();
        this.transport = new OpenRouterTransport(this.gson);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<MCAgentsProvider.AIWorkflowResult<List<String>>> decideCategories(AIPlatform platform, String modelId, AIAccount account, String prompt, Map<String, String> categories) {
        if (categories == null || categories.isEmpty()) {
            return CompletableFuture.completedFuture(new MCAgentsProvider.AIWorkflowResult<>(Collections.emptyList(), 0, 0, 0));
        }

        return CompletableFuture.supplyAsync(() -> {
            JsonObject requestBody = ChatRequests.body(modelId);

            JsonArray messages = new JsonArray();
            ChatRequests.addSystemMessage(messages, "You are an AI assistant. Your task is to review the user prompt and the available tool categories, then select ALL relevant category IDs in a single call to handle the user's request. You MUST use the 'select_categories' tool.", modelId);

            StringBuilder contentBuilder = new StringBuilder("Available Categories:\n");
            categories.forEach((id, desc) -> contentBuilder.append("- ").append(id).append(": ").append(desc).append("\n"));
            contentBuilder.append("\nUser Prompt: ").append(prompt);
            ChatRequests.addUserMessage(messages, contentBuilder.toString());
            requestBody.add("messages", messages);

            // Inject a forced tool call to guarantee strict JSON array output
            ChatRequests.forceFunction(requestBody, "select_categories", "Selects the appropriate categories needed.", CATEGORIES_SCHEMA);

            HttpRequest request = transport.request(platform, account, requestBody);
            return transport.withRetry("Failed to call AI to decide categories", () -> {
                JsonObject jsonResponse = transport.sendForJsonObject(request);
                int[] usage = ChatResponses.readUsage(jsonResponse);
                List<String> selected = ChatResponses.readStringArrayArgument(jsonResponse, "select_categories", "categories");
                return new MCAgentsProvider.AIWorkflowResult<>(selected, usage[0], usage[1], usage[2]);
            });
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<MCAgentsProvider.AIWorkflowResult<List<String>>> selectTools(AIPlatform platform, String modelId, AIAccount account, String prompt, List<AITool> tools) {
        if (tools == null || tools.isEmpty()) {
            return CompletableFuture.completedFuture(new MCAgentsProvider.AIWorkflowResult<>(Collections.emptyList(), 0, 0, 0));
        }

        return CompletableFuture.supplyAsync(() -> {
            JsonObject requestBody = ChatRequests.body(modelId);

            JsonArray messages = new JsonArray();
            ChatRequests.addSystemMessage(messages, "You are an AI assistant. Review the user prompt and the available tools, of which only the names and descriptions are shown (no parameter schemas). Select the names of every tool needed to fulfil the request. You MUST use the 'select_tools' tool.", modelId);

            StringBuilder contentBuilder = new StringBuilder("Available Tools:\n");
            for (AITool tool : tools) {
                contentBuilder.append("- ").append(tool.getName()).append(": ").append(tool.getDescription()).append("\n");
            }
            contentBuilder.append("\nUser Prompt: ").append(prompt);
            ChatRequests.addUserMessage(messages, contentBuilder.toString());
            requestBody.add("messages", messages);

            // Force a select_tools call so the model returns a strict array of tool names.
            ChatRequests.forceFunction(requestBody, "select_tools", "Selects the names of the tools needed to answer the prompt.", TOOLS_SCHEMA);

            HttpRequest request = transport.request(platform, account, requestBody);
            return transport.withRetry("Failed to call AI to select tools", () -> {
                JsonObject jsonResponse = transport.sendForJsonObject(request);
                int[] usage = ChatResponses.readUsage(jsonResponse);
                List<String> selected = ChatResponses.readStringArrayArgument(jsonResponse, "select_tools", "tools");
                return new MCAgentsProvider.AIWorkflowResult<>(selected, usage[0], usage[1], usage[2]);
            });
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<MCAgentsProvider.AIWorkflowResult<List<MCAgentsProvider.ToolCall>>> decideTools(AIPlatform platform, String modelId, AIAccount account, String prompt, List<AITool> tools) {
        return CompletableFuture.supplyAsync(() -> {
            JsonObject requestBody = ChatRequests.body(modelId);

            JsonArray messages = new JsonArray();
            ChatRequests.addSystemMessage(messages, "You are a Minecraft AI assistant. CRITICAL INSTRUCTION: If the user asks for multiple distinct pieces of information (e.g., name AND UUID, or date AND time), you MUST invoke ALL necessary tools simultaneously in parallel. Do not wait for one tool's response to call another.", modelId);
            ChatRequests.addUserMessage(messages, prompt);
            requestBody.add("messages", messages);

            ChatRequests.offerTools(requestBody, tools);

            HttpRequest request = transport.request(platform, account, requestBody);
            return transport.withRetry("Failed to call AI to decide tools", () -> {
                JsonObject jsonResponse = transport.sendForJsonObject(request);
                int[] usage = ChatResponses.readUsage(jsonResponse);
                List<MCAgentsProvider.ToolCall> calls = ChatResponses.readToolCalls(jsonResponse, gson);
                return new MCAgentsProvider.AIWorkflowResult<>(calls, usage[0], usage[1], usage[2]);
            });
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
            JsonObject requestBody = ChatRequests.body(modelId);

            JsonArray messages = new JsonArray();
            ChatRequests.addSystemMessage(messages, "You are a helpful Minecraft AI assistant in an ongoing conversation. Use the previous messages as context and answer naturally and concisely.", modelId);

            if (history != null) {
                for (int i = 0; i < history.size(); i++) {
                    boolean lastPriorTurn = (i == history.size() - 1);
                    ChatRequests.addChatTurn(messages, history.get(i), lastPriorTurn && ChatRequests.supportsExplicitCaching(modelId));
                }
            }

            ChatRequests.addUserMessage(messages, message);
            requestBody.add("messages", messages);

            HttpRequest request = transport.request(platform, account, requestBody);
            return transport.withRetry("Failed to continue the AI chat", () -> {
                JsonObject jsonResponse = transport.sendForJsonObject(request);
                int[] usage = ChatResponses.readUsage(jsonResponse);
                String content = ChatResponses.readContent(jsonResponse);
                if (content != null) {
                    return new MCAgentsProvider.AIResponse(content, usage[0], usage[1], usage[2]);
                }
                throw new RuntimeException("Unexpected response format from AI (no message content in choices).");
            });
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<MCAgentsProvider.AIResponse> generateFinalSummary(AIPlatform platform, String modelId, AIAccount account, String originalPrompt, String toolResults) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                JsonObject requestBody = ChatRequests.body(modelId);

                JsonArray messages = new JsonArray();
                ChatRequests.addSystemMessage(messages, "You are a helpful Minecraft AI assistant. Answer the user based on the tool results provided. Keep it concise and natural.\n\n[System Tool Results]:\n" + toolResults, modelId);
                ChatRequests.addUserMessage(messages, originalPrompt);
                requestBody.add("messages", messages);

                // The summary is not retried: a failure is reported in the answer itself.
                HttpResponse<String> response = transport.send(transport.request(platform, account, requestBody));

                int statusCode = response.statusCode();
                if (statusCode == 401 || statusCode == 403) {
                    return new MCAgentsProvider.AIResponse(OpenRouterTransport.authErrorMessage(statusCode, response.body()), 0, 0, 0);
                }
                if (statusCode >= 400) {
                    return new MCAgentsProvider.AIResponse("API Error (HTTP " + statusCode + "): " + OpenRouterTransport.extractProviderError(response.body()), 0, 0, 0);
                }

                JsonElement parsedElement = JsonParser.parseString(response.body());
                if (!parsedElement.isJsonObject()) {
                    return new MCAgentsProvider.AIResponse("Error parsing AI response. Not a JSON object. Raw Response: " + response.body(), 0, 0, 0);
                }

                JsonObject jsonResponse = parsedElement.getAsJsonObject();
                int[] usage = ChatResponses.readUsage(jsonResponse);
                String content = ChatResponses.readContent(jsonResponse);
                if (content != null) {
                    return new MCAgentsProvider.AIResponse(content, usage[0], usage[1], usage[2]);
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
