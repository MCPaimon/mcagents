package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.bukkit.event.SetTokenEvent;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Tool to set tokens.
 * Logic: Fully dynamic. Safely sets the token exclusively for the target AIAccount.
 */
public class SetTokenTool implements AITool {

    /**
     * The provider this tool stores the token through.
     */
    private final MCAgentsProvider provider;

    /**
     * Constructs the tool.
     *
     * @param provider The provider the tool stores the token through.
     */
    public SetTokenTool(MCAgentsProvider provider) {
        this.provider = provider;
    }

    /** {@inheritDoc} */
    @Override
    public String getName() { return "set_token"; }

    /** {@inheritDoc} */
    @Override
    public String getDescription() { return "Sets the account's OpenRouter API token. Can optionally specify 'targetAccountType' and 'targetAccountUuid' to set for another entity like a clan."; }

    /** {@inheritDoc} */
    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"token\": { \"type\": \"string\" },"
                + "    \"targetAccountType\": { \"type\": \"string\", \"description\": \"Optional. The account type to modify (e.g., player, guild, server). Defaults to current account if empty.\" },"
                + "    \"targetAccountUuid\": { \"type\": \"string\", \"description\": \"Optional. The UUID of the target account. Defaults to current account if empty.\" }"
                + "  },"
                + "  \"required\": [\"token\"]"
                + "}";
    }

    /** {@inheritDoc} */
    @Override
    public List<String> getCategories() {
        return List.of("account_management");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, AIAccount account) {
        String token = (String) arguments.get("token");

        if (token == null || token.isBlank()) {
            return CompletableFuture.completedFuture("Error: 'token' parameter is missing.");
        }

        Object rawTargetType = arguments.get("targetAccountType");
        Object rawTargetUuid = arguments.get("targetAccountUuid");
        String targetType = rawTargetType != null ? (String) rawTargetType : account.accountType();
        String targetUuid = rawTargetUuid != null ? (String) rawTargetUuid : account.accountUuid();

        // Permission Check: only the server, OP players, or holders of the admin token node may touch other accounts (fails closed)
        Optional<String> denied = ToolPermissions.requireTargetAccess(account, targetType, targetUuid,
                Permissions.ADMIN_TOKEN, "set tokens for other accounts");
        if (denied.isPresent()) {
            return CompletableFuture.completedFuture(denied.get());
        }

        SetTokenEvent event = new SetTokenEvent(account, targetType, targetUuid, token);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return CompletableFuture.completedFuture("Error: " + event.getCancelReason());
        }

        return provider.setupAccount(targetType, targetUuid, token)
                .thenApply(updatedAccount -> "Success. The OpenRouter token has been set for account type [" + targetType + "].");
    }
}
