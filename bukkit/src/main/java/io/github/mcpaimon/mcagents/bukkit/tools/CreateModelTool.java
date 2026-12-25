package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.bukkit.event.CreateModelEvent;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Registers an OpenRouter model, so accounts can choose it. */
final class CreateModelTool implements AgentTool {

    private final MCAgentsProvider provider;

    CreateModelTool(MCAgentsProvider provider) {
        this.provider = provider;
    }

    @Override
    public String getName() {
        return "create_model";
    }

    @Override
    public String getDescription() {
        return "Registers an OpenRouter model name into the local server database. This tool DOES NOT train or create actual AI models externally; it only saves the string identifier (e.g., 'deepseek/deepseek-v4-flash') locally for the Minecraft plugin to use. Requires OP status or the mcpaimon.mcagents.admin.model permission. Provide 'modelId'.";
    }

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

    @Override
    public List<String> getCategories() {
        return List.of("system_management", "admin");
    }

    @Override
    public String getPermission() {
        return Permissions.ADMIN_MODEL;
    }

    @Override
    public boolean needsConfirmation() {
        return true;
    }

    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
        Optional<String> denial = AdminAccess.denial(caller, Permissions.ADMIN_MODEL, "register new models");
        if (denial.isPresent()) {
            return CompletableFuture.completedFuture(denial.get());
        }
        String model = ToolArguments.text(arguments, "modelId");
        if (model.isEmpty()) {
            return CompletableFuture.completedFuture("Error: 'modelId' must be provided.");
        }
        CreateModelEvent event = new CreateModelEvent(caller, model);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return CompletableFuture.completedFuture("Error: " + event.getCancelReason());
        }
        return this.provider.models().thenCompose(models -> models.stream().anyMatch(model::equalsIgnoreCase)
                ? CompletableFuture.completedFuture("Error: Model '" + model + "' is already registered.")
                : this.provider.addModel(model)
                        .thenApply(added -> "Success: Registered OpenRouter model '" + model + "'.")
                        .exceptionally(error -> "Error: Failed to register model. " + ErrorText.of(error)));
    }
}
