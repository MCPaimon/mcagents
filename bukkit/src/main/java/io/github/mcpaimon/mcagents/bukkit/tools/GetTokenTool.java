package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.bukkit.event.GetTokenEvent;
import io.github.mcpaimon.mcagents.bukkit.event.TokenActionEvent;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Tells whether an account has an API key. What it returns goes to an AI service, so it never holds the key. */
final class GetTokenTool extends TokenTool {

    private final MCAgentsProvider provider;

    GetTokenTool(MCAgentsProvider provider) {
        super("view");
        this.provider = provider;
    }

    @Override
    public String getName() {
        return "get_token";
    }

    @Override
    public String getDescription() {
        return "Tells whether the target account has an API token set for an AI provider. It never returns the token itself. Can optionally specify 'targetAccountType' and 'targetAccountUuid'.";
    }

    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"targetAccountType\": { \"type\": \"string\", \"description\": \"Optional. The account type to view.\" },"
                + "    \"targetAccountUuid\": { \"type\": \"string\", \"description\": \"Optional. The UUID of the target account.\" },"
                + "    \"provider\": { \"type\": \"string\", \"description\": \"Optional. The AI provider the key is for. OpenRouter if empty.\" }"
                + "  }"
                + "}";
    }

    @Override
    TokenActionEvent event(ToolCaller caller, ToolCaller target, Map<String, Object> arguments) {
        return new GetTokenEvent(caller, target);
    }

    @Override
    CompletableFuture<String> run(ToolCaller caller, ToolCaller target, String provider) {
        return this.provider.hasKey(target, provider).thenApply(found -> found
                ? "A token for " + provider + " is set on account type [" + target.accountType() + "]."
                : "Notice: No token for " + provider + " registered on account type [" + target.accountType() + "].");
    }
}
