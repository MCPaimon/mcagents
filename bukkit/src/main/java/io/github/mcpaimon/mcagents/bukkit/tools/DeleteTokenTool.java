package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.bukkit.event.DeleteTokenEvent;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Tool to delete tokens (sets to empty string).
 * Logic: Fully dynamic. Safely deletes the token exclusively for the target AIAccount.
 */
public class DeleteTokenTool implements AITool {

    /**
     * The provider this tool removes the token through.
     */
    private final MCAgentsProvider provider;

    /**
     * Constructs the tool.
     *
     * @param provider The provider the tool removes the token through.
     */
    public DeleteTokenTool(MCAgentsProvider provider) {
        this.provider = provider;
    }

    /** {@inheritDoc} */
    @Override
    public String getName() { return "delete_token"; }

    /** {@inheritDoc} */
    @Override
    public String getDescription() { return "Deletes (resets) the AI token for the account. Provide 'platformName' (e.g., openai) to delete it for a specific platform. Can optionally specify 'targetAccountType' and 'targetAccountUuid' to delete for another entity like a clan."; }

    /** {@inheritDoc} */
    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"platformName\": { \"type\": \"string\", \"description\": \"The name of the platform\" },"
                + "    \"targetAccountType\": { \"type\": \"string\", \"description\": \"Optional. The account type to modify (e.g., player, console, clan).\" },"
                + "    \"targetAccountUuid\": { \"type\": \"string\", \"description\": \"Optional. The UUID of the target account.\" }"
                + "  }"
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
        String platformName = (String) arguments.get("platformName");
        Object rawTargetType = arguments.get("targetAccountType");
        Object rawTargetUuid = arguments.get("targetAccountUuid");
        String targetType = rawTargetType != null ? (String) rawTargetType : account.accountType();
        String targetUuid = rawTargetUuid != null ? (String) rawTargetUuid : account.accountUuid();

        // Permission Check: only console or OP players may touch other accounts (fails closed)
        Optional<String> denied = ToolPermissions.requireTargetAccess(account, targetType, targetUuid, "delete tokens for other accounts");
        if (denied.isPresent()) {
            return CompletableFuture.completedFuture(denied.get());
        }

        DeleteTokenEvent event = new DeleteTokenEvent(account, targetType, targetUuid, platformName);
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

                return provider.setupAccount(targetType, targetUuid, pId, "")
                        .thenApply(updatedAccount -> "Success. The token for '" + platformName + "' has been deleted for account type [" + targetType + "].");
            });
        }

        // Reset token to empty string to effectively "delete" it
        return provider.setupAccount(targetType, targetUuid, account.platformId(), "")
                .thenApply(updatedAccount -> "Success. The token for the active session has been deleted for account type [" + targetType + "].");
    }
}
