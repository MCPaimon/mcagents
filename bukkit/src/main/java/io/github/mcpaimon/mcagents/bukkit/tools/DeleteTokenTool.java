package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.bukkit.event.DeleteTokenEvent;
import io.github.mcpaimon.mcagents.bukkit.event.TokenActionEvent;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Deletes an account's API key by storing a blank one. */
final class DeleteTokenTool extends TokenTool {

    private final MCAgentsProvider provider;

    DeleteTokenTool(MCAgentsProvider provider) {
        super("delete");
        this.provider = provider;
    }

    @Override
    public String getName() {
        return "delete_token";
    }

    @Override
    public String getDescription() {
        return "Deletes (resets) the account's API token for an AI provider. Can optionally specify 'targetAccountType' and 'targetAccountUuid' to delete for another entity like a clan.";
    }

    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"targetAccountType\": { \"type\": \"string\", \"description\": \"Optional. The account type to modify (e.g., player, guild, server).\" },"
                + "    \"targetAccountUuid\": { \"type\": \"string\", \"description\": \"Optional. The UUID of the target account.\" },"
                + "    \"provider\": { \"type\": \"string\", \"description\": \"Optional. The AI provider the key is for. OpenRouter if empty.\" }"
                + "  }"
                + "}";
    }

    @Override
    public boolean needsConfirmation() {
        return true;
    }

    @Override
    TokenActionEvent event(ToolCaller caller, ToolCaller target, Map<String, Object> arguments) {
        return new DeleteTokenEvent(caller, target);
    }

    @Override
    CompletableFuture<String> run(ToolCaller caller, ToolCaller target, String provider) {
        return this.provider.saveKey(target, provider, "").thenApply(deleted ->
                "Success. The token for " + provider + " has been deleted for account type [" + target.accountType() + "].");
    }
}
