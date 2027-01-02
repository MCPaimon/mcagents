package io.github.mcpaimon.mcagents.common.prompt;

import io.github.mcengine.mclibs.api.agent.PromptLibrary;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.api.agent.ToolCaller;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

/** Every saved prompt: the server's own, and each account's from the database. */
public final class SavedPrompts implements PromptLibrary {

    /** What an account may store: the AI writes prompts for players, so there has to be an end. */
    private static final int MAX_PROMPTS = 50;
    private static final int MAX_LENGTH = 4000;
    private static final String TOO_LONG = "A prompt has at most " + MAX_LENGTH + " characters.";
    private static final Pattern ID = Pattern.compile("[a-z0-9_-]{1,64}");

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
     * @return A future holding false when the id is taken. It fails when the
     *         id is not allowed or the prompt of an account is over a limit.
     */
    public CompletableFuture<Boolean> create(ToolCaller caller, SavedPrompt prompt) {
        if (prompt.id() == null || !ID.matcher(prompt.id()).matches()) {
            return refused("The id of a prompt has 1 to 64 lower case letters, digits, '_' or '-'.");
        }
        if (caller.isServer()) {
            return CompletableFuture.completedFuture(this.serverPrompts.register(prompt));
        }
        if (prompt.prompt().length() > MAX_LENGTH) {
            return refused(TOO_LONG);
        }
        return this.accountPrompts.all(caller).thenCompose(own -> {
            if (own.stream().anyMatch(existing -> existing.id().equals(prompt.id()))) {
                return CompletableFuture.completedFuture(false);
            }
            return own.size() >= MAX_PROMPTS ? refused("You already have " + MAX_PROMPTS + " prompts, which is the limit.")
                    : this.accountPrompts.add(caller, prompt).thenApply(saved -> true);
        });
    }

    private static CompletableFuture<Boolean> refused(String reason) {
        return CompletableFuture.failedFuture(new IllegalArgumentException(reason));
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

    /**
     * Replaces the text and the tools of a prompt.
     *
     * @param caller The server or an account.
     * @param prompt The prompt as it shall be.
     * @return A future holding false when the caller has no prompt of its id. It fails when the text is too long.
     */
    public CompletableFuture<Boolean> update(ToolCaller caller, SavedPrompt prompt) {
        if (caller.isServer()) {
            return CompletableFuture.completedFuture(this.serverPrompts.update(prompt));
        }
        return prompt.prompt().length() > MAX_LENGTH ? refused(TOO_LONG) : this.accountPrompts.update(caller, prompt);
    }

    /**
     * Deletes a prompt.
     *
     * @param caller The server or an account.
     * @param id     The prompt id.
     * @return A future holding false when the caller has no such prompt.
     */
    public CompletableFuture<Boolean> delete(ToolCaller caller, String id) {
        return caller.isServer() ? CompletableFuture.completedFuture(this.serverPrompts.delete(id))
                : this.accountPrompts.delete(caller, id);
    }

    /**
     * Names the prompts of whoever asks.
     *
     * @param caller The server or an account.
     * @return A future holding the ids in order.
     */
    public CompletableFuture<List<String>> ids(ToolCaller caller) {
        return caller.isServer() ? CompletableFuture.completedFuture(this.serverPrompts.ids().stream().sorted().toList())
                : this.accountPrompts.all(caller).thenApply(own -> own.stream().map(SavedPrompt::id).toList());
    }
}
