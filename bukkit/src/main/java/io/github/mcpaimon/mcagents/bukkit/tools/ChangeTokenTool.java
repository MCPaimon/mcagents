package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.bukkit.event.ChangeTokenEvent;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Tool to change tokens.
 * Logic: Fully dynamic. It applies changes strictly to the target AIAccount,
 * making it perfectly safe for players, guilds, the server, or other custom caller types.
 */
public class ChangeTokenTool implements AITool {

    /**
     * The provider this tool replaces the token through.
     */
    private final MCAgentsProvider provider;

    /**
     * Constructs the tool.
     *
     * @param provider The provider the tool replaces the token through.
     */
    public ChangeTokenTool(MCAgentsProvider provider) {
        this.provider = provider;
    }

    /** {@inheritDoc} */
    @Override
    public String getName() { return "change_token"; }

    /** {@inheritDoc} */
    @Override
    public String getDescription() { return "Changes the account's OpenRouter API token. Can optionally specify 'targetAccountType' and 'targetAccountUuid' to change for another entity like a clan."; }

    /** {@inheritDoc} */
    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"newToken\": { \"type\": \"string\" },"
                + "    \"targetAccountType\": { \"type\": \"string\", \"description\": \"Optional. The account type to modify (e.g., player, guild, server). Defaults to current account if empty.\" },"
                + "    \"targetAccountUuid\": { \"type\": \"string\", \"description\": \"Optional. The UUID of the target account. Defaults to current account if empty.\" }"
                + "  },"
                + "  \"required\": [\"newToken\"]"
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
        String newToken = (String) arguments.get("newToken");

        if (newToken == null || newToken.isBlank()) {
            return CompletableFuture.completedFuture("Error: 'newToken' parameter is missing.");
        }

        Object rawTargetType = arguments.get("targetAccountType");
        Object rawTargetUuid = arguments.get("targetAccountUuid");
        String targetType = rawTargetType != null ? (String) rawTargetType : account.accountType();
        String targetUuid = rawTargetUuid != null ? (String) rawTargetUuid : account.accountUuid();

        // Permission Check: only the server, OP players, or holders of the admin token node may touch other accounts (fails closed)
        Optional<String> denied = ToolPermissions.requireTargetAccess(account, targetType, targetUuid,
                Permissions.ADMIN_TOKEN, "change tokens for other accounts");
        if (denied.isPresent()) {
            return CompletableFuture.completedFuture(denied.get());
        }

        ChangeTokenEvent event = new ChangeTokenEvent(account, targetType, targetUuid, newToken);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return CompletableFuture.completedFuture("Error: " + event.getCancelReason());
        }

        return provider.setupAccount(targetType, targetUuid, newToken)
                .thenApply(updatedAccount -> "Success. The OpenRouter token has been updated for account type [" + targetType + "].");
    }
}
