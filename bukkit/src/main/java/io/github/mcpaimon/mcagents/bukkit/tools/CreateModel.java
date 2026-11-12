package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.tools.AITool;
import io.github.mcpaimon.mcagents.bukkit.event.CreateModelEvent;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Tool to create and register a new OpenRouter model.
 * Logic: Requires OP status or {@code mcpaimon.mcagents.admin.model} (if executed by a player) to execute. Prevents creating duplicate models.
 */
public class CreateModel implements AITool {

    /**
     * The provider this tool registers the model through.
     */
    private final MCAgentsProvider provider;
    /**
     * Reads the model ids already registered, so an existing model is reported
     * rather than registered twice.
     */
    private final Supplier<CompletableFuture<List<String>>> getModelIdsFunc;

    /**
     * Constructs the tool.
     *
     * @param provider        The provider the model is registered through.
     * @param getModelIdsFunc Supplies the model ids already registered.
     */
    public CreateModel(MCAgentsProvider provider, Supplier<CompletableFuture<List<String>>> getModelIdsFunc) {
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
        return "Registers an OpenRouter model name into the local server database. This tool DOES NOT train or create actual AI models externally; it only saves the string identifier (e.g., 'deepseek/deepseek-v4-flash') locally for the Minecraft plugin to use. Requires OP status or the mcpaimon.mcagents.admin.model permission. Provide 'modelId'.";
    }

    /** {@inheritDoc} */
    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"modelId\": { \"type\": \"string\", \"description\": \"The OpenRouter model identifier to save locally (e.g., deepseek/deepseek-v4-flash)\" }"
                + "  },"
                + "  \"required\": [\"modelId\"]"
                + "}";
    }

    /** {@inheritDoc} */
    @Override
    public List<String> getCategories() {
        return List.of("system_management", "admin");
    }

    /**
     * Gates the tool on the admin model node, so only operators and holders of
     * that node are ever offered it.
     *
     * @return {@link Permissions#ADMIN_MODEL}.
     */
    @Override
    public String getPermission() {
        return Permissions.ADMIN_MODEL;
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, AIAccount account) {
        // Permission Check: the server, online OP players, or holders of the admin model node (fails closed)
        Optional<String> denied = ToolPermissions.requireOp(account, Permissions.ADMIN_MODEL, "register new models");
        if (denied.isPresent()) {
            return CompletableFuture.completedFuture(denied.get());
        }

        String modelId = (String) arguments.get("modelId");

        if (modelId == null || modelId.isBlank()) {
            return CompletableFuture.completedFuture("Error: 'modelId' must be provided.");
        }

        CreateModelEvent event = new CreateModelEvent(account, modelId);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return CompletableFuture.completedFuture("Error: " + event.getCancelReason());
        }

        // Check whether the model is already registered using the provided supplier
        return getModelIdsFunc.get().thenCompose(existingModelIds -> {
            boolean modelExists = existingModelIds.stream()
                    .anyMatch(id -> id.equalsIgnoreCase(modelId));

            if (modelExists) {
                return CompletableFuture.completedFuture("Error: Model '" + modelId + "' is already registered.");
            }

            // If not exists, proceed to register
            return provider.registerModel(modelId)
                    .thenApply(model -> "Success: Registered OpenRouter model '" + model.modelId() + "'.")
                    .exceptionally(throwable -> "Error: Failed to register model. " + throwable.getMessage());
        });
    }
}
