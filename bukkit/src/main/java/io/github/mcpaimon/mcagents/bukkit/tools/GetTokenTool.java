package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.bukkit.event.GetTokenEvent;
import io.github.mcpaimon.mcagents.bukkit.event.TokenActionEvent;
import io.github.mcpaimon.mcagents.common.account.AccountStore;
import io.github.mcpaimon.mcagents.common.account.ApiKeyResolver;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Looks up an account's API key. */
final class GetTokenTool extends TokenTool {

    private final AccountStore accounts;
    private final ApiKeyResolver keys;

    GetTokenTool(AccountStore accounts, ApiKeyResolver keys) {
        super("view");
        this.accounts = accounts;
        this.keys = keys;
    }

    @Override
    public String getName() {
        return "get_token";
    }

    @Override
    public String getDescription() {
        return "Retrieves the target account's OpenRouter API token. Can optionally specify 'targetAccountType' and 'targetAccountUuid'.";
    }

    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"targetAccountType\": { \"type\": \"string\", \"description\": \"Optional. The account type to view.\" },"
                + "    \"targetAccountUuid\": { \"type\": \"string\", \"description\": \"Optional. The UUID of the target account.\" }"
                + "  }"
                + "}";
    }

    @Override
    TokenActionEvent event(ToolCaller caller, ToolCaller target, Map<String, Object> arguments) {
        return new GetTokenEvent(caller, target);
    }

    @Override
    CompletableFuture<String> run(ToolCaller caller, ToolCaller target, Map<String, Object> arguments) {
        CompletableFuture<String> key = isSame(caller, target) ? this.keys.resolve(caller) : this.accounts.storedKey(target);
        return key.thenApply(found -> found.isBlank()
                ? "Notice: No OpenRouter token registered on account type [" + target.accountType() + "]."
                : "The current OpenRouter token on account type [" + target.accountType() + "] is: `" + found + "`");
    }
}
