package io.github.mcpaimon.mcagents.common.prompt;

import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.api.database.AgentDatabase;
import io.github.mcpaimon.mcagents.common.account.Accounts;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** The prompts accounts saved for themselves. */
public final class AccountPrompts {

    private final AgentDatabase database;

    /**
     * Creates the store.
     *
     * @param database Where the prompts are kept.
     */
    public AccountPrompts(AgentDatabase database) {
        this.database = database;
    }

    /**
     * Saves a prompt unless the account already has one with its id.
     *
     * @param caller The account.
     * @param prompt The prompt.
     * @return A future that completes once it is stored.
     */
    public CompletableFuture<Void> add(ToolCaller caller, SavedPrompt prompt) {
        return Accounts.with(caller, account -> this.database.addPrompt(account, prompt));
    }

    /**
     * Finds one of an account's prompts.
     *
     * @param caller The account.
     * @param id     The prompt id.
     * @return A future holding the prompt, empty when there is none.
     */
    public CompletableFuture<Optional<SavedPrompt>> get(ToolCaller caller, String id) {
        return Accounts.with(caller, account -> this.database.prompt(account, id));
    }

    /**
     * Lists an account's prompts.
     *
     * @param caller The account.
     * @return A future holding the prompts.
     */
    public CompletableFuture<List<SavedPrompt>> all(ToolCaller caller) {
        return Accounts.with(caller, this.database::prompts);
    }

    /**
     * Replaces the tools a prompt is limited to.
     *
     * @param caller The account.
     * @param id     The prompt id.
     * @param tools  The tool names.
     * @return A future holding whether the prompt exists.
     */
    public CompletableFuture<Boolean> updateTools(ToolCaller caller, String id, List<String> tools) {
        return Accounts.with(caller, account -> this.database.updatePromptTools(account, id, tools));
    }

    /**
     * Replaces the text and the tools of a prompt.
     *
     * @param caller The account.
     * @param prompt The prompt as it shall be.
     * @return A future holding whether the prompt exists.
     */
    public CompletableFuture<Boolean> update(ToolCaller caller, SavedPrompt prompt) {
        return Accounts.with(caller, account -> this.database.updatePrompt(account, prompt));
    }

    /**
     * Deletes a prompt.
     *
     * @param caller The account.
     * @param id     The prompt id.
     * @return A future holding whether there was one.
     */
    public CompletableFuture<Boolean> delete(ToolCaller caller, String id) {
        return Accounts.with(caller, account -> this.database.deletePrompt(account, id));
    }
}
