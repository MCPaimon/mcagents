package io.github.mcpaimon.mcagents.common.prompt;

import io.github.mcengine.mclibs.api.agent.PromptLibrary;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.api.agent.ToolCaller;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Every saved prompt: the server's own, and each account's from the database. */
public final class SavedPrompts implements PromptLibrary {

    private final PromptRegistry serverPrompts;
    private final AccountPrompts accountPrompts;

    /**
     * Creates the library.
     *
     * @param serverPrompts  The server's prompts.
     * @param accountPrompts The prompts of each account.
     */
    public SavedPrompts(PromptRegistry serverPrompts, AccountPrompts accountPrompts) {
        this.serverPrompts = serverPrompts;
        this.accountPrompts = accountPrompts;
    }

    @Override
    public List<String> serverPromptIds() {
        return this.serverPrompts.ids();
    }

    @Override
    public Optional<SavedPrompt> serverPrompt(String id) {
        return this.serverPrompts.find(id);
    }

    @Override
    public CompletableFuture<List<SavedPrompt>> accountPrompts(ToolCaller caller) {
        return this.accountPrompts.all(caller);
    }

    @Override
    public CompletableFuture<Optional<SavedPrompt>> accountPrompt(ToolCaller caller, String id) {
        return this.accountPrompts.get(caller, id);
    }

    @Override
    public boolean reload() {
        return this.serverPrompts.reload();
    }

    /**
     * Finds a prompt of whoever asks.
     *
     * @param caller The server or an account.
     * @param id     The prompt id.
     * @return A future holding the prompt, empty when the caller has none with the id.
     */
    public CompletableFuture<Optional<SavedPrompt>> find(ToolCaller caller, String id) {
        return caller.isServer() ? CompletableFuture.completedFuture(this.serverPrompts.find(id))
                : this.accountPrompts.get(caller, id);
    }

    /**
     * Saves a new prompt. A taken id is left as it is.
     *
     * @param caller The server or an account.
     * @param prompt The prompt.
     * @return A future holding false when the id is taken.
     */
    public CompletableFuture<Boolean> create(ToolCaller caller, SavedPrompt prompt) {
        if (caller.isServer()) {
            return CompletableFuture.completedFuture(this.serverPrompts.register(prompt));
        }
        return this.accountPrompts.get(caller, prompt.id()).thenCompose(existing -> existing.isPresent()
                ? CompletableFuture.completedFuture(false)
                : this.accountPrompts.add(caller, prompt).thenApply(saved -> true));
    }

    /**
     * Replaces the tools a prompt is limited to.
     *
     * @param caller The server or an account.
     * @param id     The prompt id.
     * @param tools  The tool names.
     * @return A future holding false when the caller has no such prompt.
     */
    public CompletableFuture<Boolean> updateTools(ToolCaller caller, String id, List<String> tools) {
        return caller.isServer() ? CompletableFuture.completedFuture(this.serverPrompts.updateTools(id, tools))
                : this.accountPrompts.updateTools(caller, id, tools);
    }
}
