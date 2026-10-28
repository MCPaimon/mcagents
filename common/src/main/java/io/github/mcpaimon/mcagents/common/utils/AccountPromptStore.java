package io.github.mcpaimon.mcagents.common.utils;

import io.github.mcpaimon.mcagents.api.database.IAIDatabase;
import io.github.mcpaimon.mcagents.api.model.AIPrompt;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * The prompts an account saved for itself, kept in storage.
 *
 * <p>The server's own prompts live in {@code prompts.json} and are held by
 * {@link PromptRegistry}; these belong to one account each, so every
 * operation is scoped by the owner's type and identifier.</p>
 *
 * <p><strong>Internal.</strong> This package sits behind
 * {@link io.github.mcpaimon.mcagents.common.MCAgentsProvider}: it is public only
 * because the provider lives in the parent package, and no module outside
 * {@code common} may name it. That boundary is enforced by
 * {@code ArchitectureBoundaryTest}, the same way the storage backends and the
 * workflow client are kept out of reach.</p>
 */
public final class AccountPromptStore {

    /**
     * The storage backend the prompts live in.
     */
    private final IAIDatabase database;

    /**
     * Builds the store.
     *
     * @param database The storage backend the prompts live in.
     */
    public AccountPromptStore(IAIDatabase database) {
        this.database = database;
    }

    /**
     * Saves a prompt for an account; an existing id is returned unchanged.
     *
     * @param accountType The owner's type.
     * @param accountUuid The owner's identifier.
     * @param promptId    The prompt id.
     * @param prompt      The prompt text.
     * @param tools       The comma separated tools it is limited to; blank for none.
     * @return A future completing with the stored prompt.
     */
    public CompletableFuture<AIPrompt> create(String accountType, String accountUuid, String promptId, String prompt, String tools) {
        return this.database.createPrompt(accountType, accountUuid, promptId, prompt, tools);
    }

    /**
     * Reads one of an account's prompts.
     *
     * @param accountType The owner's type.
     * @param accountUuid The owner's identifier.
     * @param promptId    The prompt id.
     * @return A future completing with the prompt, empty when the account has none by that id.
     */
    public CompletableFuture<Optional<AIPrompt>> get(String accountType, String accountUuid, String promptId) {
        return this.database.getPrompt(accountType, accountUuid, promptId);
    }

    /**
     * Lists every prompt of an account.
     *
     * @param accountType The owner's type.
     * @param accountUuid The owner's identifier.
     * @return A future completing with the prompts.
     */
    public CompletableFuture<List<AIPrompt>> all(String accountType, String accountUuid) {
        return this.database.getPromptsByAccount(accountType, accountUuid);
    }

    /**
     * Replaces the tools one of an account's prompts is limited to.
     *
     * @param accountType The owner's type.
     * @param accountUuid The owner's identifier.
     * @param promptId    The prompt id.
     * @param tools       The comma separated tools.
     * @return A future completing with the updated prompt, empty when there is none by that id.
     */
    public CompletableFuture<Optional<AIPrompt>> updateTools(String accountType, String accountUuid, String promptId, String tools) {
        return this.database.updatePromptTools(accountType, accountUuid, promptId, tools);
    }

    /**
     * Deletes one of an account's prompts.
     *
     * @param accountType The owner's type.
     * @param accountUuid The owner's identifier.
     * @param promptId    The prompt id.
     * @return A future completing once it is gone.
     */
    public CompletableFuture<Void> delete(String accountType, String accountUuid, String promptId) {
        return this.database.deletePrompt(accountType, accountUuid, promptId);
    }
}
