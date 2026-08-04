package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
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
 * making it perfectly safe for players, consoles, clans, or other custom account types.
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
    public String getDescription() { return "Changes the AI token for the account. Provide 'platformName' (e.g., openai) to change it for a specific platform. Can optionally specify 'targetAccountType' and 'targetAccountUuid' to change for another entity like a clan."; }

    /** {@inheritDoc} */
    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"platformName\": { \"type\": \"string\", \"description\": \"The name of the platform\" },"
                + "    \"newToken\": { \"type\": \"string\" },"
                + "    \"targetAccountType\": { \"type\": \"string\", \"description\": \"Optional. The account type to modify (e.g., player, console, clan). Defaults to current account if empty.\" },"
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

        String platformName = (String) arguments.get("platformName");
        Object rawTargetType = arguments.get("targetAccountType");
        Object rawTargetUuid = arguments.get("targetAccountUuid");
        String targetType = rawTargetType != null ? (String) rawTargetType : account.accountType();
        String targetUuid = rawTargetUuid != null ? (String) rawTargetUuid : account.accountUuid();

        // Permission Check: only console or OP players may touch other accounts (fails closed)
        Optional<String> denied = ToolPermissions.requireTargetAccess(account, targetType, targetUuid, "change tokens for other accounts");
        if (denied.isPresent()) {
            return CompletableFuture.completedFuture(denied.get());
        }

        ChangeTokenEvent event = new ChangeTokenEvent(account, targetType, targetUuid, platformName, newToken);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return CompletableFuture.completedFuture("Error: " + event.getCancelReason());
        }

        if (platformName != null && !platformName.isBlank()) {
            return provider.getPlatforms().thenCompose(platforms -> {
                Optional<AIPlatform> targetOpt = platforms.stream()
                        .filter(p -> p.displayName().equalsIgnoreCase(platformName))
                        .findFirst();

                if (targetOpt.isEmpty()) {
                    return CompletableFuture.completedFuture("Error: Unknown platform '" + platformName + "'.");
                }

                int pId = targetOpt.get().id();

                return provider.setupAccount(targetType, targetUuid, pId, newToken)
                        .thenApply(updatedAccount -> "Success. The token for '" + platformName + "' has been updated for account type [" + targetType + "].");
            });
        }

        return provider.setupAccount(targetType, targetUuid, account.platformId(), newToken)
                .thenApply(updatedAccount -> "Success. The token for the active session has been updated for account type [" + targetType + "].");
    }
}
