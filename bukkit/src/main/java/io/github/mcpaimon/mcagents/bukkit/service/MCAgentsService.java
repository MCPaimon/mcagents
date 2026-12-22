package io.github.mcpaimon.mcagents.bukkit.service;

import io.github.mcengine.mclibs.api.agent.AgentCredential;
import io.github.mcengine.mclibs.api.agent.AgentReply;
import io.github.mcengine.mclibs.api.agent.AgentRequest;
import io.github.mcengine.mclibs.api.agent.AgentService;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.Modality;
import io.github.mcengine.mclibs.api.agent.PromptLibrary;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** The agent service other plugins find with Bukkit's services manager. */
public final class MCAgentsService implements AgentService {

    private final MCAgentsProvider provider;
    private final PromptLibrary prompts;

    /**
     * Creates the service.
     *
     * @param provider What answers the calls.
     * @param prompts  The saved prompts.
     */
    public MCAgentsService(MCAgentsProvider provider, PromptLibrary prompts) {
        this.provider = provider;
        this.prompts = prompts;
    }

    @Override
    public String model(Modality modality) {
        return this.provider.settings().model(modality);
    }

    @Override
    public String token() {
        return this.provider.settings().serverKey();
    }

    @Override
    public String url() {
        return this.provider.settings().url();
    }

    @Override
    public void registerCategory(String id, String description) {
        this.provider.categories().register(id, description);
    }

    @Override
    public void registerTool(AgentTool tool) {
        this.provider.tools().register(tool);
    }

    @Override
    public Optional<AgentTool> tool(String name) {
        return this.provider.tools().find(name);
    }

    @Override
    public CompletableFuture<Optional<AgentCredential>> resolveCredential(ToolCaller caller) {
        return this.provider.runner().resolveCredential(caller);
    }

    @Override
    public CompletableFuture<AgentReply> send(AgentRequest request) {
        return this.provider.runner().send(request);
    }

    @Override
    public CompletableFuture<Void> log(ToolCaller caller, String model, String transcript, int totalTokens) {
        return this.provider.accounts().log(caller, model, transcript, totalTokens);
    }

    @Override
    public PromptLibrary prompts() {
        return this.prompts;
    }
}
