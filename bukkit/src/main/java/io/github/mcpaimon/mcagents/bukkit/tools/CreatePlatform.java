package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.bukkit.event.CreatePlatformEvent;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Tool to create and register a new AI platform.
 * Logic: Requires OP status (if executed by player) to execute. Prevents creating duplicates.
 */
public class CreatePlatform implements AITool {

    /**
     * The provider this tool registers the platform through.
     */
    private final MCAgentsProvider provider;

    /**
     * Constructs the tool.
     *
     * @param provider The provider the tool registers the platform through.
     */
    public CreatePlatform(MCAgentsProvider provider) {
        this.provider = provider;
    }

    /** {@inheritDoc} */
    @Override
    public String getName() {
        return "create_platform";
    }

    /** {@inheritDoc} */
    @Override
    public String getDescription() {
        return "Creates and registers a new AI platform. Requires OP status. Provide 'displayName' and 'url'.";
    }

    /** {@inheritDoc} */
    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"displayName\": { \"type\": \"string\", \"description\": \"The display name of the platform (e.g., openai, deepseek)\" },"
                + "    \"url\": { \"type\": \"string\", \"description\": \"The base API URL for the platform\" }"
                + "  },"
                + "  \"required\": [\"displayName\", \"url\"]"
                + "}";
    }

    /** {@inheritDoc} */
    @Override
    public List<String> getCategories() {
        return List.of("system_management", "admin");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, AIAccount account) {
        // Permission Check: console or online OP players only (fails closed)
        Optional<String> denied = ToolPermissions.requireOp(account, "create new platforms");
        if (denied.isPresent()) {
            return CompletableFuture.completedFuture(denied.get());
        }

        String displayName = (String) arguments.get("displayName");
        String url = (String) arguments.get("url");

        if (displayName == null || displayName.isBlank() || url == null || url.isBlank()) {
            return CompletableFuture.completedFuture("Error: Both 'displayName' and 'url' must be provided and cannot be blank.");
        }

        CreatePlatformEvent event = new CreatePlatformEvent(account, displayName, url);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return CompletableFuture.completedFuture("Error: " + event.getCancelReason());
        }

        return provider.getPlatforms().thenCompose(platforms -> {
            boolean exists = platforms.stream().anyMatch(p -> p.displayName().equalsIgnoreCase(displayName));
            if (exists) {
                return CompletableFuture.completedFuture("Error: Platform '" + displayName + "' already exists.");
            }

            return provider.registerPlatform(displayName, url)
                    .thenApply(platform -> "Success: Registered new platform '" + platform.displayName() + "' with ID: " + platform.id())
                    .exceptionally(throwable -> "Error: Failed to register platform. " + throwable.getMessage());
        });
    }
}
