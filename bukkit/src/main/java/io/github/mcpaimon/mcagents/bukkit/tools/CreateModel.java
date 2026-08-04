package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.bukkit.event.CreateModelEvent;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * Tool to create and register a new AI model for a specific platform.
 * Logic: Requires OP status (if executed by player) to execute. Prevents creating duplicate models on the same platform.
 */
public class CreateModel implements AITool {

    /**
     * The provider this tool registers the model through.
     */
    private final MCAgentsProvider provider;
    /**
     * Reads the model ids already registered under a platform, so an existing
     * model is reported rather than registered twice.
     */
    private final Function<Integer, CompletableFuture<List<String>>> getModelIdsFunc;

    /**
     * Constructs the tool.
     *
     * @param provider         The provider the model is registered through.
     * @param getModelIdsFunc  Supplies the model ids a platform already carries.
     */
    public CreateModel(MCAgentsProvider provider, Function<Integer, CompletableFuture<List<String>>> getModelIdsFunc) {
        this.provider = provider;
        this.getModelIdsFunc = getModelIdsFunc;
    }

    /** {@inheritDoc} */
    @Override
    public String getName() {
        return "create_model";
    }

    /** {@inheritDoc} */
    @Override
    public String getDescription() {
        return "Registers a model name into the local server database for a specific platform. This tool DOES NOT train or create actual AI models externally; it only saves the string identifier (e.g., 'gpt-4o') locally for the Minecraft plugin to use. Requires OP status. Provide 'platformName' and 'modelId'.";
    }

    /** {@inheritDoc} */
    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"platformName\": { \"type\": \"string\", \"description\": \"The display name of the existing platform\" },"
                + "    \"modelId\": { \"type\": \"string\", \"description\": \"The model identifier string to save locally (e.g., gpt-4o, deepseek-chat)\" }"
                + "  },"
                + "  \"required\": [\"platformName\", \"modelId\"]"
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
        Optional<String> denied = ToolPermissions.requireOp(account, "register new models");
        if (denied.isPresent()) {
            return CompletableFuture.completedFuture(denied.get());
        }

        String platformName = (String) arguments.get("platformName");
        String modelId = (String) arguments.get("modelId");

        if (platformName == null || platformName.isBlank() || modelId == null || modelId.isBlank()) {
            return CompletableFuture.completedFuture("Error: Both 'platformName' and 'modelId' must be provided.");
        }

        CreateModelEvent event = new CreateModelEvent(account, platformName, modelId);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return CompletableFuture.completedFuture("Error: " + event.getCancelReason());
        }

        return provider.getPlatforms().thenCompose(platforms -> {
            Optional<AIPlatform> targetOpt = platforms.stream()
                    .filter(p -> p.displayName().equalsIgnoreCase(platformName))
                    .findFirst();

            if (targetOpt.isEmpty()) {
                return CompletableFuture.completedFuture("Error: Unknown platform '" + platformName + "'. Create the platform first.");
            }

            AIPlatform platform = targetOpt.get();

            // Check if model already exists on this platform using provided function
            return getModelIdsFunc.apply(platform.id()).thenCompose(existingModelIds -> {
                boolean modelExists = existingModelIds.stream()
                        .anyMatch(id -> id.equalsIgnoreCase(modelId));

                if (modelExists) {
                    return CompletableFuture.completedFuture("Error: Model '" + modelId + "' already exists under platform '" + platformName + "'.");
                }

                // If not exists, proceed to register
                return provider.registerModel(platform.id(), modelId)
                        .thenApply(model -> "Success: Registered model '" + model.modelId() + "' under platform '" + platform.displayName() + "'.")
                        .exceptionally(throwable -> "Error: Failed to register model. " + throwable.getMessage());
            });
        });
    }
}
