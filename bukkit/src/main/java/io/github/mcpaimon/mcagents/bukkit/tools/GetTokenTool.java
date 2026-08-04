package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.bukkit.event.GetTokenEvent;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Tool to view tokens.
 * Logic: Fully dynamic. Safely retrieves the token exclusively for the target AIAccount.
 */
public class GetTokenTool implements AITool {

    /**
     * The provider this tool reads the token status through.
     */
    private final MCAgentsProvider provider;

    /**
     * Constructs the tool.
     *
     * @param provider The provider the tool reads the token status through.
     */
    public GetTokenTool(MCAgentsProvider provider) {
        this.provider = provider;
    }

    /** {@inheritDoc} */
    @Override
    public String getName() { return "get_token"; }

    /** {@inheritDoc} */
    @Override
    public String getDescription() { return "Retrieves the target account's API token. Provide 'platformName' (e.g., openai, deepseek) to get the token for a specific platform. Can optionally specify 'targetAccountType' and 'targetAccountUuid'."; }

    /** {@inheritDoc} */
    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"platformName\": { \"type\": \"string\", \"description\": \"The name of the platform\" },"
                + "    \"targetAccountType\": { \"type\": \"string\", \"description\": \"Optional. The account type to view.\" },"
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
        Optional<String> denied = ToolPermissions.requireTargetAccess(account, targetType, targetUuid, "view tokens for other accounts");
        if (denied.isPresent()) {
            return CompletableFuture.completedFuture(denied.get());
        }

        GetTokenEvent event = new GetTokenEvent(account, targetType, targetUuid, platformName);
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

                return provider.fetchAccount(targetType, targetUuid, pId)
                        .thenApply(targetAccountOpt -> {
                            if (targetAccountOpt.isEmpty() || targetAccountOpt.get().token().isBlank()) {
                                return "Notice: No API token registered for '" + platformName + "' on account type [" + targetType + "].";
                            }
                            return "The current token for '" + platformName + "' on account type [" + targetType + "] is: `" + targetAccountOpt.get().token() + "`";
                        });
            });
        }

        if (targetType.equals(account.accountType()) && targetUuid.equals(account.accountUuid())) {
             return CompletableFuture.completedFuture("The current token for the active session on account type [" + targetType + "] is: `" + account.token() + "`");
        } else {
            return provider.fetchAccount(targetType, targetUuid, account.platformId())
                    .thenApply(targetAccountOpt -> {
                        if (targetAccountOpt.isEmpty() || targetAccountOpt.get().token().isBlank()) {
                            return "Notice: No API token registered for active platform on account type [" + targetType + "].";
                        }
                        return "The current token for active platform on account type [" + targetType + "] is: `" + targetAccountOpt.get().token() + "`";
                    });
        }
    }
}
