package io.github.mcpaimon.common;

import io.github.mcpaimon.api.database.IAIDatabase;
import io.github.mcpaimon.api.model.*;
import io.github.mcpaimon.api.provider.IAIAccountProvider;
import io.github.mcpaimon.api.tools.AITool;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BiFunction;

/**
 * Provides the main workflow integration for the AI system, handling prompt sending,
 * tool execution loops, and managing core AI functionalities including platforms,
 * models, accounts, active sessions, tools, and categories.
 * API Tokens are automatically encrypted before being stored in the database.
 */
public class MCAgentsProvider {
    /**
     * The default account type used if none is specified.
     */
    private static final String DEFAULT_ACCOUNT_TYPE = "player";

    /**
     * The maximum number of tool execution iterations allowed per prompt to prevent infinite loops.
     */
    private final int maxWorkflowIterations;
    
    /**
     * The database interface for data retrieval and storage.
     */
    private final IAIDatabase database;
    
    /**
     * A thread-safe map storing registered AI tools by their names.
     */
    private final Map<String, AITool> registeredTools = new ConcurrentHashMap<>();
    
    /**
     * A thread-safe map storing registered tool categories and their descriptions.
     */
    private final Map<String, String> registeredCategories = new ConcurrentHashMap<>();

    /**
     * The AES secret key specification used for encrypting and decrypting tokens.
     */
    private final SecretKeySpec secretKey;

    /**
     * Secure random instance for generating Initialization Vectors (IV).
     */
    private final SecureRandom secureRandom;

    /**
     * Constructs a new MCAgentsProvider instance.
     *
     * @param database              The database implementation.
     * @param tokenSecret           The secret key string used for encryption.
     * @param maxWorkflowIterations The maximum number of tool iterations to prevent infinite loops.
     */
    public MCAgentsProvider(IAIDatabase database, String tokenSecret, int maxWorkflowIterations) {
        this.database = database;
        this.secretKey = generateEncryptionKey(tokenSecret);
        this.secureRandom = new SecureRandom();
        this.maxWorkflowIterations = maxWorkflowIterations;
    }

    /**
     * Generates a valid AES 256-bit SecretKeySpec from the provided string using SHA-256 hash.
     *
     * @param secret The secret string to generate the key from.
     * @return The generated SecretKeySpec.
     */
    private SecretKeySpec generateEncryptionKey(String secret) {
        try {
            if (secret == null || secret.isBlank()) {
                secret = "default_fallback_secret_do_not_use_in_prod";
            }
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] key = sha.digest(secret.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(key, "AES");
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate encryption key", e);
        }
    }

    /**
     * Encrypts the provided string using AES/CBC/PKCS5Padding with a random IV.
     * The result is a Base64 string containing both the IV and the ciphertext.
     *
     * @param strToEncrypt The plain text token to encrypt.
     * @return The Base64 encoded encrypted token with IV.
     */
    private String encrypt(String strToEncrypt) {
        if (strToEncrypt == null || strToEncrypt.isBlank()) return strToEncrypt;
        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            byte[] iv = new byte[16];
            secureRandom.nextBytes(iv);
            IvParameterSpec ivParameterSpec = new IvParameterSpec(iv);
            
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, ivParameterSpec);
            byte[] encrypted = cipher.doFinal(strToEncrypt.getBytes(StandardCharsets.UTF_8));
            
            // Combine IV and encrypted data
            byte[] combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
            
            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            System.err.println("[MCAgents] Error while encrypting token: " + e.toString());
            return strToEncrypt;
        }
    }

    /**
     * Decrypts the provided string using AES/CBC/PKCS5Padding.
     * Extracts the IV from the first 16 bytes of the decoded Base64 string.
     *
     * @param strToDecrypt The encrypted Base64 string.
     * @return The decrypted plain text token.
     */
    private String decrypt(String strToDecrypt) {
        if (strToDecrypt == null || strToDecrypt.isBlank()) return strToDecrypt;
        try {
            byte[] decoded = Base64.getDecoder().decode(strToDecrypt);
            
            if (decoded.length < 16) {
                return strToDecrypt; // Not long enough to contain an IV, likely a plaintext fallback
            }
            
            byte[] iv = new byte[16];
            System.arraycopy(decoded, 0, iv, 0, 16);
            IvParameterSpec ivParameterSpec = new IvParameterSpec(iv);
            
            byte[] encrypted = new byte[decoded.length - 16];
            System.arraycopy(decoded, 16, encrypted, 0, encrypted.length);
            
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey, ivParameterSpec);
            
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception e) {
            // Failsafe: return original string if decryption fails (e.g., legacy plain text token)
            return strToDecrypt;
        }
    }

    /**
     * Registers a new AI platform in the database.
     *
     * @param displayName The display name of the AI platform.
     * @param url         The base URL of the AI platform API.
     * @return A CompletableFuture containing the newly created AIPlatform object.
     */
    public CompletableFuture<AIPlatform> registerPlatform(String displayName, String url) { 
        return this.database.createPlatform(displayName, url); 
    }

    /**
     * Registers a new AI model under a specific platform.
     *
     * @param platformId The ID of the platform to associate the model with.
     * @param modelId    The identifier of the AI model.
     * @return A CompletableFuture containing the newly created AIModel object.
     */
    public CompletableFuture<AIModel> registerModel(int platformId, String modelId) { 
        return this.database.createModel(platformId, modelId); 
    }
    
    /**
     * Creates or updates an AI account for a specific user and platform.
     * The token is securely encrypted before storage.
     *
     * @param accountType The type of the account (e.g., "player").
     * @param accountUuid The unique identifier of the account owner.
     * @param platformId  The ID of the associated platform.
     * @param token       The API token for the platform.
     * @return A CompletableFuture containing the updated or created AIAccount object.
     */
    public CompletableFuture<AIAccount> setupAccount(String accountType, String accountUuid, int platformId, String token) { 
        String encryptedToken = encrypt(token);
        return this.database.createOrUpdateAccount(accountType, accountUuid, platformId, encryptedToken)
            .thenApply(acc -> new AIAccount(
                acc.accountType(), 
                acc.accountUuid(), 
                acc.platformId(), 
                decrypt(acc.token()), 
                acc.createdAt(), 
                acc.updatedAt()
            )); 
    }
    
    /**
     * Fetches an existing AI account from the database and decrypts its token.
     *
     * @param accountType The type of the account.
     * @param accountUuid The unique identifier of the account owner.
     * @param platformId  The ID of the associated platform.
     * @return A CompletableFuture containing an Optional AIAccount.
     */
    public CompletableFuture<Optional<AIAccount>> fetchAccount(String accountType, String accountUuid, int platformId) { 
        return this.database.getAccount(accountType, accountUuid, platformId).thenApply(opt -> {
            if (opt.isPresent()) {
                AIAccount acc = opt.get();
                return Optional.of(new AIAccount(
                    acc.accountType(), 
                    acc.accountUuid(), 
                    acc.platformId(), 
                    decrypt(acc.token()), 
                    acc.createdAt(), 
                    acc.updatedAt()
                ));
            }
            return opt;
        });
    }

    /**
     * Sets the active AI session for a specific account.
     *
     * @param accountType The type of the account.
     * @param accountUuid The unique identifier of the account owner.
     * @param platformId  The ID of the platform to be used.
     * @param modelId     The identifier of the model to be used.
     * @return A CompletableFuture representing the completion of the operation.
     */
    public CompletableFuture<Void> setActiveSession(String accountType, String accountUuid, int platformId, String modelId) {
        return this.database.setActiveSession(accountType, accountUuid, platformId, modelId);
    }

    /**
     * Retrieves the current active AI session for an account.
     *
     * @param accountType The type of the account.
     * @param accountUuid The unique identifier of the account owner.
     * @return A CompletableFuture containing an Optional AIActiveSession.
     */
    public CompletableFuture<Optional<AIActiveSession>> getActiveSession(String accountType, String accountUuid) {
        return this.database.getActiveSession(accountType, accountUuid);
    }

    /**
     * Creates and registers a new tool category. 
     * Prevents duplicate registration and prints a warning message if it already exists.
     *
     * @param categoryId  The unique identifier of the category.
     * @param description A brief description of the category.
     */
    public void createCategory(String categoryId, String description) {
        if (this.registeredCategories.containsKey(categoryId)) {
            System.out.println("This category " + categoryId + " is registered");
            return;
        }
        this.registeredCategories.put(categoryId, description);
    }

    /**
     * Retrieves all registered tool categories.
     *
     * @return A copy of the map containing all category IDs and their descriptions.
     */
    public Map<String, String> getAllCategories() {
        return new HashMap<>(this.registeredCategories);
    }

    /**
     * Registers a new AI tool.
     * Prevents duplicate registration and prints a warning message if the tool name already exists.
     *
     * @param tool The AITool instance to be registered.
     */
    public void registerTool(AITool tool) {
        String toolName = tool.getName();
        
        if (this.registeredTools.containsKey(toolName)) {
            System.out.println("[MCAgents Warning] Registration skipped: tool '" + toolName + "' is already registered.");
            return;
        }
        
        this.registeredTools.put(toolName, tool); 
    }

    /**
     * Retrieves all registered AI tools.
     *
     * @return A list of all registered AITool instances.
     */
    public List<AITool> getAllRegisteredTools() { return new ArrayList<>(this.registeredTools.values()); }
    
    /**
     * Executes a specific AI tool by its name with the provided arguments.
     *
     * @param toolName  The name of the tool to execute.
     * @param arguments The arguments to pass to the tool.
     * @param account   The account initiating the tool execution.
     * @return A CompletableFuture containing the string result of the execution.
     */
    public CompletableFuture<String> executeToolCall(String toolName, Map<String, Object> arguments, AIAccount account) {
        AITool tool = registeredTools.get(toolName);
        if (tool == null) {
            return CompletableFuture.completedFuture("Error: Unknown Tool '" + toolName + "'");
        }
        return tool.execute(arguments, account);
    }

    /**
     * Executes a specific AI tool by its name, resolving it from a caller-provided lookup first
     * and falling back to the globally registered tools if not found.
     * This allows executing tools that have not been registered (e.g. when testing another plugin).
     *
     * @param toolName   The name of the tool to execute.
     * @param arguments  The arguments to pass to the tool.
     * @param account    The account initiating the tool execution.
     * @param toolLookup A lookup of explicitly provided tools, keyed by name.
     * @return A CompletableFuture containing the string result of the execution.
     */
    private CompletableFuture<String> executeToolCall(String toolName, Map<String, Object> arguments, AIAccount account, Map<String, AITool> toolLookup) {
        AITool tool = toolLookup.get(toolName);
        if (tool == null) {
            tool = registeredTools.get(toolName);
        }
        if (tool == null) {
            return CompletableFuture.completedFuture("Error: Unknown Tool '" + toolName + "'");
        }
        return tool.execute(arguments, account);
    }

    /**
     * Inserts a new AI chat log into the database.
     *
     * @param accountType     The type of the account.
     * @param accountUuid     The unique identifier of the account owner.
     * @param platformId      The ID of the associated platform.
     * @param modelId         The identifier of the AI model.
     * @param chatHistory     The accumulated chat history string.
     * @param tokenTotalUsage The total token usage for the session.
     * @return A CompletableFuture containing the saved AILog object.
     */
    public CompletableFuture<AILog> insertLog(String accountType, String accountUuid, int platformId, String modelId, String chatHistory, int tokenTotalUsage) {
        return this.database.insertLog(accountType, accountUuid, platformId, modelId, chatHistory, tokenTotalUsage);
    }

    /**
     * Sends a prompt to the AI using a dynamic account provider.
     * This is highly recommended for cross-plugin compatibility (e.g., Clan plugins, Discord bots).
     *
     * @param provider   The dynamic account provider instance.
     * @param platformId The ID of the AI platform.
     * @param modelId    The ID of the AI model.
     * @param prompt     The user's input prompt.
     * @param aiClient   The client used to communicate with the AI API.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPrompt(IAIAccountProvider provider, int platformId, String modelId, String prompt, IAIWorkflowClient aiClient) {
        return sendPrompt(provider.getAccountType(), provider.getAccountUuid(), platformId, modelId, prompt, aiClient, null);
    }

    /**
     * Sends a prompt to the AI, processes any tool calls required, and returns the final response.
     *
     * @param accountType The type of account.
     * @param accountUuid The UUID of the account.
     * @param platformId  The ID of the AI platform.
     * @param modelId     The ID of the AI model.
     * @param prompt      The user's input prompt.
     * @param aiClient    The client used to communicate with the AI API.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPrompt(String accountType, String accountUuid, int platformId, String modelId, String prompt, IAIWorkflowClient aiClient) {
        return sendPrompt(accountType, accountUuid, platformId, modelId, prompt, aiClient, null);
    }

    /**
     * Sends a prompt to the AI, processes any tool calls required, and returns the final response.
     * Allows an interceptor to modify or append context to the tool results before final summary.
     *
     * @param accountType           The type of account.
     * @param accountUuid           The UUID of the account.
     * @param platformId            The ID of the AI platform.
     * @param modelId               The ID of the AI model.
     * @param prompt                The user's input prompt.
     * @param aiClient              The client used to communicate with the AI API.
     * @param preSummaryInterceptor A function to intercept and modify tool results before sending to the AI.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPrompt(String accountType, String accountUuid, int platformId, String modelId, String prompt, IAIWorkflowClient aiClient, BiFunction<AIAccount, String, String> preSummaryInterceptor) {
        String type = (accountType == null || accountType.isBlank()) ? DEFAULT_ACCOUNT_TYPE : accountType;

        return this.fetchAccount(type, accountUuid, platformId).thenCompose(accountOpt -> {
            if (accountOpt.isEmpty() || accountOpt.get().token().isBlank()) {
                return CompletableFuture.completedFuture(new AIResponse("Error: No API token found. Please register your token first.", 0, 0, 0));
            }
            AIAccount account = accountOpt.get();

            return this.database.getPlatform(platformId).thenCompose(platformOpt -> {
                if (platformOpt.isEmpty()) return CompletableFuture.completedFuture(new AIResponse("Error: Platform not found.", 0, 0, 0));
                
                AIPlatform platform = platformOpt.get();
                
                // Start the multi-step execution loop
                return executeWorkflowLoop(platform, modelId, account, prompt, "", 0, aiClient, preSummaryInterceptor, 0, 0, 0);
            });
        });
    }

    /**
     * Sends a prompt to the AI restricted to a specific set of tools, using a dynamic account provider.
     * This is a convenience overload that delegates to the full implementation without an interceptor.
     *
     * @param provider   The dynamic account provider instance.
     * @param platformId The ID of the AI platform.
     * @param modelId    The ID of the AI model.
     * @param prompt     The user's input prompt.
     * @param tools      The explicit set of tools the AI is allowed to use.
     * @param aiClient   The client used to communicate with the AI API.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPromptWithTools(IAIAccountProvider provider, int platformId, String modelId, String prompt, List<AITool> tools, IAIWorkflowClient aiClient) {
        return sendPromptWithTools(provider.getAccountType(), provider.getAccountUuid(), platformId, modelId, prompt, tools, aiClient, null);
    }

    /**
     * Sends a prompt to the AI restricted to a specific set of tools.
     * This is a convenience overload that delegates to the full implementation without an interceptor.
     *
     * @param accountType The type of account.
     * @param accountUuid The UUID of the account.
     * @param platformId  The ID of the AI platform.
     * @param modelId     The ID of the AI model.
     * @param prompt      The user's input prompt.
     * @param tools       The explicit set of tools the AI is allowed to use.
     * @param aiClient    The client used to communicate with the AI API.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPromptWithTools(String accountType, String accountUuid, int platformId, String modelId, String prompt, List<AITool> tools, IAIWorkflowClient aiClient) {
        return sendPromptWithTools(accountType, accountUuid, platformId, modelId, prompt, tools, aiClient, null);
    }

    /**
     * Sends a prompt to the AI restricted to a specific, caller-provided set of tools.
     * <p>
     * Unlike {@link #sendPrompt}, this method bypasses the automatic category selection step,
     * so the AI never decides which tool set to use. Instead, the AI may only choose from the
     * exact tools supplied here. The provided tools do not need to be registered beforehand,
     * which makes this ideal for isolating and testing the tools of another plugin.
     *
     * @param accountType           The type of account.
     * @param accountUuid           The UUID of the account.
     * @param platformId            The ID of the AI platform.
     * @param modelId               The ID of the AI model.
     * @param prompt                The user's input prompt.
     * @param tools                 The explicit set of tools the AI is allowed to use.
     * @param aiClient              The client used to communicate with the AI API.
     * @param preSummaryInterceptor A function to intercept and modify tool results before sending to the AI.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPromptWithTools(String accountType, String accountUuid, int platformId, String modelId, String prompt, List<AITool> tools, IAIWorkflowClient aiClient, BiFunction<AIAccount, String, String> preSummaryInterceptor) {
        String type = (accountType == null || accountType.isBlank()) ? DEFAULT_ACCOUNT_TYPE : accountType;
        List<AITool> providedTools = (tools == null) ? Collections.emptyList() : new ArrayList<>(tools);

        return this.fetchAccount(type, accountUuid, platformId).thenCompose(accountOpt -> {
            if (accountOpt.isEmpty() || accountOpt.get().token().isBlank()) {
                return CompletableFuture.completedFuture(new AIResponse("Error: No API token found. Please register your token first.", 0, 0, 0));
            }
            AIAccount account = accountOpt.get();

            return this.database.getPlatform(platformId).thenCompose(platformOpt -> {
                if (platformOpt.isEmpty()) return CompletableFuture.completedFuture(new AIResponse("Error: Platform not found.", 0, 0, 0));

                AIPlatform platform = platformOpt.get();

                // Start the multi-step execution loop using only the provided tools
                return executeWorkflowLoopWithTools(platform, modelId, account, prompt, providedTools, "", 0, aiClient, preSummaryInterceptor, 0, 0, 0);
            });
        });
    }

    /**
     * Recursively handles the multi-step workflow allowing the AI to autonomously decide when to stop calling tools.
     */
    private CompletableFuture<AIResponse> executeWorkflowLoop(
            AIPlatform platform, String modelId, AIAccount account, String originalPrompt, 
            String accumulatedToolResults, int currentIteration, IAIWorkflowClient aiClient, 
            BiFunction<AIAccount, String, String> preSummaryInterceptor, 
            int accumulatedPromptTokens, int accumulatedCompletionTokens, int accumulatedTotalTokens) {

        // Force termination if the iteration limit is reached to prevent infinite loops
        if (currentIteration >= this.maxWorkflowIterations) {
            return finalizeWorkflow(platform, modelId, account, originalPrompt, accumulatedToolResults, aiClient, preSummaryInterceptor, accumulatedPromptTokens, accumulatedCompletionTokens, accumulatedTotalTokens);
        }

        // Provide context to the AI so it knows what has already been executed
        String decisionPrompt = originalPrompt;
        if (!accumulatedToolResults.isEmpty()) {
            decisionPrompt = originalPrompt + "\n\n--- Context from previous tool actions ---\n" + accumulatedToolResults + "\n-----------------------------------\nBased on the results above, do you need to execute more tools to fully answer the original prompt? If the information is sufficient, return an empty tool call list.";
        }
        
        final String finalDecisionPrompt = decisionPrompt;
        
        // Step 1: AI decides which categories to use based on current context
        return aiClient.decideCategories(platform, modelId, account, finalDecisionPrompt, this.getAllCategories()).thenCompose(categoryResult -> {
            List<AITool> filteredTools = new ArrayList<>();
            List<String> selectedCategories = categoryResult.data();
            
            if (selectedCategories != null && !selectedCategories.isEmpty()) {
                for (AITool tool : this.getAllRegisteredTools()) {
                    boolean hasMatchingCategory = tool.getCategories().stream().anyMatch(selectedCategories::contains);
                    if (hasMatchingCategory) {
                        filteredTools.add(tool);
                    }
                }
            }

            // Step 2: AI decides which specific tools to call
            return aiClient.decideTools(platform, modelId, account, finalDecisionPrompt, filteredTools).thenCompose(toolResult -> {
                List<ToolCall> toolCalls = toolResult.data();
                
                int newPromptTokens = accumulatedPromptTokens + categoryResult.promptTokens() + toolResult.promptTokens();
                int newCompletionTokens = accumulatedCompletionTokens + categoryResult.completionTokens() + toolResult.completionTokens();
                int newTotalTokens = accumulatedTotalTokens + categoryResult.totalTokens() + toolResult.totalTokens();
                
                // Trigger condition: AI decides to stop by not calling any tools
                if (toolCalls == null || toolCalls.isEmpty()) {
                    String finalResults = accumulatedToolResults.isEmpty() ? "No tools were used." : accumulatedToolResults;
                    return finalizeWorkflow(platform, modelId, account, originalPrompt, finalResults, aiClient, preSummaryInterceptor, newPromptTokens, newCompletionTokens, newTotalTokens);
                }

                // Execute the chosen tools
                List<CompletableFuture<String>> executionFutures = new ArrayList<>();
                for (ToolCall call : toolCalls) {
                    CompletableFuture<String> execution = this.executeToolCall(call.toolName(), call.arguments(), account)
                            .thenApply(result -> "Step " + (currentIteration + 1) + " - Tool '" + call.toolName() + "' Result:\n" + result + "\n");
                    executionFutures.add(execution);
                }

                // Step 3: Wait for all tools to finish, accumulate results, and loop
                return CompletableFuture.allOf(executionFutures.toArray(new CompletableFuture[0])).thenCompose(v -> {
                    StringBuilder newResults = new StringBuilder(accumulatedToolResults);
                    for (CompletableFuture<String> f : executionFutures) {
                        newResults.append(f.join());
                    }
                    
                    // Recursive call for the next iteration
                    return executeWorkflowLoop(platform, modelId, account, originalPrompt, newResults.toString(), currentIteration + 1, aiClient, preSummaryInterceptor, newPromptTokens, newCompletionTokens, newTotalTokens);
                });
            });
        });
    }

    /**
     * Recursively handles the multi-step workflow using only an explicit, caller-provided set of tools.
     * This mirrors {@link #executeWorkflowLoop} but skips the category selection step entirely,
     * exposing the AI to exactly the tools supplied by the caller.
     */
    private CompletableFuture<AIResponse> executeWorkflowLoopWithTools(
            AIPlatform platform, String modelId, AIAccount account, String originalPrompt,
            List<AITool> providedTools, String accumulatedToolResults, int currentIteration,
            IAIWorkflowClient aiClient, BiFunction<AIAccount, String, String> preSummaryInterceptor,
            int accumulatedPromptTokens, int accumulatedCompletionTokens, int accumulatedTotalTokens) {

        // Force termination if the iteration limit is reached to prevent infinite loops
        if (currentIteration >= this.maxWorkflowIterations) {
            return finalizeWorkflow(platform, modelId, account, originalPrompt, accumulatedToolResults, aiClient, preSummaryInterceptor, accumulatedPromptTokens, accumulatedCompletionTokens, accumulatedTotalTokens);
        }

        // Provide context to the AI so it knows what has already been executed
        String decisionPrompt = originalPrompt;
        if (!accumulatedToolResults.isEmpty()) {
            decisionPrompt = originalPrompt + "\n\n--- Context from previous tool actions ---\n" + accumulatedToolResults + "\n-----------------------------------\nBased on the results above, do you need to execute more tools to fully answer the original prompt? If the information is sufficient, return an empty tool call list.";
        }

        final String finalDecisionPrompt = decisionPrompt;

        // Build a lookup of the provided tools so they can be executed without prior registration
        Map<String, AITool> toolLookup = new HashMap<>();
        for (AITool tool : providedTools) {
            toolLookup.put(tool.getName(), tool);
        }

        // Skip category selection: let the AI choose only from the explicitly provided tools
        return aiClient.decideTools(platform, modelId, account, finalDecisionPrompt, providedTools).thenCompose(toolResult -> {
            List<ToolCall> toolCalls = toolResult.data();

            int newPromptTokens = accumulatedPromptTokens + toolResult.promptTokens();
            int newCompletionTokens = accumulatedCompletionTokens + toolResult.completionTokens();
            int newTotalTokens = accumulatedTotalTokens + toolResult.totalTokens();

            // Trigger condition: AI decides to stop by not calling any tools
            if (toolCalls == null || toolCalls.isEmpty()) {
                String finalResults = accumulatedToolResults.isEmpty() ? "No tools were used." : accumulatedToolResults;
                return finalizeWorkflow(platform, modelId, account, originalPrompt, finalResults, aiClient, preSummaryInterceptor, newPromptTokens, newCompletionTokens, newTotalTokens);
            }

            // Execute the chosen tools, resolving them from the provided set
            List<CompletableFuture<String>> executionFutures = new ArrayList<>();
            for (ToolCall call : toolCalls) {
                CompletableFuture<String> execution = this.executeToolCall(call.toolName(), call.arguments(), account, toolLookup)
                        .thenApply(result -> "Step " + (currentIteration + 1) + " - Tool '" + call.toolName() + "' Result:\n" + result + "\n");
                executionFutures.add(execution);
            }

            // Wait for all tools to finish, accumulate results, and loop
            return CompletableFuture.allOf(executionFutures.toArray(new CompletableFuture[0])).thenCompose(v -> {
                StringBuilder newResults = new StringBuilder(accumulatedToolResults);
                for (CompletableFuture<String> f : executionFutures) {
                    newResults.append(f.join());
                }

                // Recursive call for the next iteration
                return executeWorkflowLoopWithTools(platform, modelId, account, originalPrompt, providedTools, newResults.toString(), currentIteration + 1, aiClient, preSummaryInterceptor, newPromptTokens, newCompletionTokens, newTotalTokens);
            });
        });
    }

    /**
     * Handles the final summary generation process once the workflow loop completes.
     */
    private CompletableFuture<AIResponse> finalizeWorkflow(
            AIPlatform platform, String modelId, AIAccount account, String originalPrompt, 
            String toolResults, IAIWorkflowClient aiClient, BiFunction<AIAccount, String, String> preSummaryInterceptor,
            int promptTokens, int completionTokens, int totalTokens) {
        
        String finalToolResults = toolResults;
        if (preSummaryInterceptor != null) {
            finalToolResults = preSummaryInterceptor.apply(account, finalToolResults);
        }
        
        return aiClient.generateFinalSummary(platform, modelId, account, originalPrompt, finalToolResults).thenApply(finalResponse -> 
            new AIResponse(
                finalResponse.content(),
                promptTokens + finalResponse.promptTokens(),
                completionTokens + finalResponse.completionTokens(),
                totalTokens + finalResponse.totalTokens()
            )
        );
    }

    /**
     * Retrieves all available AI platforms.
     *
     * @return A CompletableFuture containing a list of platforms.
     */
    public CompletableFuture<List<AIPlatform>> getPlatforms() { return this.database.getAllPlatforms(); }

    /**
     * Retrieves all available models for a given platform.
     *
     * @param platformId The ID of the platform.
     * @return A CompletableFuture containing a list of models.
     */
    public CompletableFuture<List<AIModel>> getModels(int platformId) { return this.database.getModelsByPlatform(platformId); }

    /**
     * Shuts down the database connection securely.
     *
     * @return A CompletableFuture representing the shutdown task.
     */
    public CompletableFuture<Void> shutdown() { 
        return this.database.close(); 
    }

    /**
     * Record representing a tool call decision from the AI.
     */
    public record ToolCall(String toolName, Map<String, Object> arguments) {}
    
    /**
     * Record representing the final response text and token usages from the AI interaction.
     */
    public record AIResponse(String content, int promptTokens, int completionTokens, int totalTokens) {}

    /**
     * Record representing the result of an AI workflow step, generic over its data type.
     */
    public record AIWorkflowResult<T>(T data, int promptTokens, int completionTokens, int totalTokens) {}

    /**
     * Client interface for managing the AI workflow calls and generating summaries.
     */
    public interface IAIWorkflowClient {
        CompletableFuture<AIWorkflowResult<List<String>>> decideCategories(AIPlatform platform, String modelId, AIAccount account, String prompt, Map<String, String> categories);
        CompletableFuture<AIWorkflowResult<List<ToolCall>>> decideTools(AIPlatform platform, String modelId, AIAccount account, String prompt, List<AITool> tools);
        CompletableFuture<AIResponse> generateFinalSummary(AIPlatform platform, String modelId, AIAccount account, String originalPrompt, String toolResults);
    }
}
