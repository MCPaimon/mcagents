package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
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
    public String getDescription() { return "Retrieves the target account's OpenRouter API token. Can optionally specify 'targetAccountType' and 'targetAccountUuid'."; }

    /** {@inheritDoc} */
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

    /** {@inheritDoc} */
    @Override
    public List<String> getCategories() {
        return List.of("account_management");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, AIAccount account) {
        Object rawTargetType = arguments.get("targetAccountType");
        Object rawTargetUuid = arguments.get("targetAccountUuid");
        String targetType = rawTargetType != null ? (String) rawTargetType : account.accountType();
        String targetUuid = rawTargetUuid != null ? (String) rawTargetUuid : account.accountUuid();

        // Permission Check: only the server, OP players, or holders of the admin token node may touch other accounts (fails closed)
        Optional<String> denied = ToolPermissions.requireTargetAccess(account, targetType, targetUuid,
                Permissions.ADMIN_TOKEN, "view tokens for other accounts");
        if (denied.isPresent()) {
            return CompletableFuture.completedFuture(denied.get());
        }

        GetTokenEvent event = new GetTokenEvent(account, targetType, targetUuid);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return CompletableFuture.completedFuture("Error: " + event.getCancelReason());
        }

        if (targetType.equals(account.accountType()) && targetUuid.equals(account.accountUuid())) {
            return CompletableFuture.completedFuture("The current OpenRouter token on account type [" + targetType + "] is: `" + account.token() + "`");
        }

        return provider.fetchAccount(targetType, targetUuid)
                .thenApply(targetAccountOpt -> {
                    if (targetAccountOpt.isEmpty() || targetAccountOpt.get().token().isBlank()) {
                        return "Notice: No OpenRouter token registered on account type [" + targetType + "].";
                    }
                    return "The current OpenRouter token on account type [" + targetType + "] is: `" + targetAccountOpt.get().token() + "`";
                });
    }
}
