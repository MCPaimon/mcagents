package io.github.mcpaimon.mcagents.bukkit.service;

import io.github.mcengine.mclibs.api.agent.PromptLibrary;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.bukkit.storage.PromptFile;
import io.github.mcpaimon.mcagents.common.prompt.AccountPrompts;
import io.github.mcpaimon.mcagents.common.prompt.PromptRegistry;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** The server's prompts from {@code prompts.json} and each account's from the database. */
public final class SavedPrompts implements PromptLibrary {

    private final PromptFile file;
    private final PromptRegistry serverPrompts;
    private final AccountPrompts accountPrompts;

    /**
     * Creates the library.
     *
     * @param file           Where the server's prompts are kept.
     * @param serverPrompts  The server's prompts in memory.
     * @param accountPrompts The prompts of each account.
     */
    public SavedPrompts(PromptFile file, PromptRegistry serverPrompts, AccountPrompts accountPrompts) {
        this.file = file;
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
        Optional<List<SavedPrompt>> read = this.file.load();
        read.ifPresent(this.serverPrompts::load);
        return read.isPresent();
    }
}
