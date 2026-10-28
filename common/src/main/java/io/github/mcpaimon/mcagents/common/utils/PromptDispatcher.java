package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.AICredential;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.AIResponse;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.ChatMessage;
import io.github.mcpaimon.mcagents.tools.AITool;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/**
 * Turns "who is asking, with which model" into a credential and hands the
 * prompt to the workflow.
 *
 * <p>Every prompt path of the provider ends here: the caller's key is resolved
 * from its type, a request without a usable key is answered with
 * {@link #MISSING_TOKEN_ERROR} instead of reaching OpenRouter, and the one
 * platform every account hangs off is resolved before the workflow runs. The
 * provider's many overloads only fill in the arguments a caller left out.</p>
 *
 * <p><strong>Internal.</strong> This package sits behind
 * {@link io.github.mcpaimon.mcagents.common.MCAgentsProvider}: it is public only
 * because the provider lives in the parent package, and no module outside
 * {@code common} may name it. That boundary is enforced by
 * {@code ArchitectureBoundaryTest}, the same way the storage backends and the
 * workflow client are kept out of reach.</p>
 */
public final class PromptDispatcher {

    /**
     * The answer returned when a prompt is sent without a usable token.
     */
    public static final String MISSING_TOKEN_ERROR = "Error: No API token found. Please register your token first.";

    /**
     * The resolver of the one platform every call goes to.
     */
    private final PlatformResolver platforms;

    /**
     * Accounts and the model each one selected.
     */
    private final AccountManager accounts;

    /**
     * The resolver deciding whose API key a request spends.
     */
    private final ApiKeyResolver apiKeys;

    /**
     * The staged prompt and tool funnel every answer is produced by.
     */
    private final AIWorkflowEngine workflow;

    /**
     * Builds the dispatcher.
     *
     * @param platforms The resolver of the one platform every call goes to.
     * @param accounts  Accounts and the model each one selected.
     * @param apiKeys   The resolver deciding whose API key a request spends.
     * @param workflow  The funnel every answer is produced by.
     */
    public PromptDispatcher(PlatformResolver platforms, AccountManager accounts, ApiKeyResolver apiKeys, AIWorkflowEngine workflow) {
        this.platforms = platforms;
        this.accounts = accounts;
        this.apiKeys = apiKeys;
        this.workflow = workflow;
    }

    /**
     * Builds the credential a caller runs with on a model it names, spending
     * the key its type resolves to.
     *
     * @param accountType The caller's type; blank is treated as a player.
     * @param accountUuid The caller's identifier within that type.
     * @param modelId     The model the prompt runs on.
     * @return A future completing with the credential; its token is blank when the caller has no key.
     */
    public CompletableFuture<AICredential> credential(String accountType, String accountUuid, String modelId) {
        String type = AccountManager.normalize(accountType);
        return this.apiKeys.resolve(type, accountUuid)
                .thenApply(token -> new AICredential(type, accountUuid, modelId, token));
    }

    /**
     * Builds the credential a caller runs with on the model it selected, or
     * the default model when it selected none.
     *
     * @param accountType The caller's type; blank is treated as a player.
     * @param accountUuid The caller's identifier within that type.
     * @return A future completing with the credential, empty when no model applies.
     */
    public CompletableFuture<Optional<AICredential>> resolveCredential(String accountType, String accountUuid) {
        String type = AccountManager.normalize(accountType);
        return this.accounts.resolveModel(type, accountUuid).thenCompose(modelId -> {
            if (modelId == null || modelId.isBlank()) {
                return CompletableFuture.completedFuture(Optional.<AICredential>empty());
            }
            return credential(type, accountUuid, modelId).thenApply(Optional::of);
        });
    }

    /**
     * Answers a prompt with the full workflow.
     *
     * @param credential  Who is asking, with which model and key.
     * @param prompt      The prompt.
     * @param interceptor A function to modify tool results before the summary; may be null.
     * @param progress    Receives progress reports; may be null.
     * @return A future completing with the answer.
     */
    public CompletableFuture<AIResponse> send(AICredential credential, String prompt,
                                              BiFunction<AIAccount, String, String> interceptor, Consumer<String> progress) {
        if (!hasToken(credential)) {
            return CompletableFuture.completedFuture(missingToken());
        }
        return this.platforms.openRouter().thenCompose(platform ->
            this.workflow.run(platform, credential.modelId(), AccountManager.toAccount(credential, platform.id()), prompt, interceptor, progress));
    }

    /**
     * Answers a prompt with only the tools the caller supplied.
     *
     * @param credential  Who is asking, with which model and key.
     * @param prompt      The prompt.
     * @param tools       The exact tools the AI may choose from; null offers none.
     * @param interceptor A function to modify tool results before the summary; may be null.
     * @param progress    Receives progress reports; may be null.
     * @return A future completing with the answer.
     */
    public CompletableFuture<AIResponse> sendWithTools(AICredential credential, String prompt, List<AITool> tools,
                                                       BiFunction<AIAccount, String, String> interceptor, Consumer<String> progress) {
        if (!hasToken(credential)) {
            return CompletableFuture.completedFuture(missingToken());
        }
        List<AITool> providedTools = (tools == null) ? Collections.emptyList() : new ArrayList<>(tools);
        return this.platforms.openRouter().thenCompose(platform ->
            this.workflow.runWithTools(platform, credential.modelId(), AccountManager.toAccount(credential, platform.id()), prompt, providedTools, interceptor, progress));
    }

    /**
     * Continues a conversation in a single call, without the tool funnel.
     *
     * @param credential Who is asking, with which model and key.
     * @param history    The prior turns, oldest first; may be null.
     * @param message    The new user message.
     * @return A future completing with the reply.
     */
    public CompletableFuture<AIResponse> continueChat(AICredential credential, List<ChatMessage> history, String message) {
        if (!hasToken(credential)) {
            return CompletableFuture.completedFuture(missingToken());
        }
        List<ChatMessage> priorTurns = (history == null) ? Collections.emptyList() : List.copyOf(history);
        return this.platforms.openRouter().thenCompose(platform ->
            this.workflow.continueChat(platform, credential.modelId(), AccountManager.toAccount(credential, platform.id()), priorTurns, message));
    }

    /**
     * Asks which of the candidate tools fit a prompt, on the account's own
     * model. Never fails: anything that goes wrong suggests nothing.
     *
     * @param account    The account whose key and model the call uses.
     * @param prompt     The prompt the candidates are matched against.
     * @param candidates The tools to consider; may be null.
     * @return A future completing with the fitting tool names, in candidate order.
     */
    public CompletableFuture<List<String>> suggestTools(AIAccount account, String prompt, List<AITool> candidates) {
        List<AITool> offered = (candidates == null) ? Collections.emptyList() : List.copyOf(candidates);
        if (account == null || offered.isEmpty() || account.token() == null || account.token().isBlank()) {
            return CompletableFuture.completedFuture(Collections.emptyList());
        }

        return this.accounts.resolveModel(account.accountType(), account.accountUuid()).thenCompose(modelId -> {
            if (modelId == null || modelId.isBlank()) {
                return CompletableFuture.completedFuture(Collections.<String>emptyList());
            }

            return this.platforms.openRouter().thenCompose(platform ->
                    this.workflow.suggestTools(platform, modelId, account, prompt, offered));
        }).exceptionally(e -> Collections.emptyList());
    }

    /**
     * Reports whether a credential carries a key to spend.
     */
    private static boolean hasToken(AICredential credential) {
        return credential != null && credential.token() != null && !credential.token().isBlank();
    }

    /**
     * The answer to a prompt sent without a key.
     */
    private static AIResponse missingToken() {
        return new AIResponse(MISSING_TOKEN_ERROR, 0, 0, 0);
    }
}
