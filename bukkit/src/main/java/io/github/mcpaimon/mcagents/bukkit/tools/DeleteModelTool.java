package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Removes a model from the list accounts can choose from. */
final class DeleteModelTool implements AgentTool {

    private final MCAgentsProvider provider;

    DeleteModelTool(MCAgentsProvider provider) {
        this.provider = provider;
    }

    @Override
    public String getName() {
        return "delete_model";
    }

    @Override
    public String getDescription() {
        return "Removes an AI model from the list players can choose from. Players who chose it have the default model again. "
                + "To correct a wrong name, add the right one with create_model first.";
    }

    @Override
    public String getParametersJsonSchema() {
        return "{\"type\":\"object\",\"properties\":{\"modelId\":{\"type\":\"string\",\"description\":"
                + "\"The model name as get_ai_settings lists it\"}},\"required\":[\"modelId\"]}";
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
        Optional<String> denial = AdminAccess.denial(caller, Permissions.ADMIN_MODEL, "remove models");
        if (denial.isPresent()) {
            return CompletableFuture.completedFuture(denial.get());
        }
        String wanted = ToolArguments.text(arguments, "modelId");
        return this.provider.models().thenCompose(models -> models.stream().filter(wanted::equalsIgnoreCase).findFirst()
                .map(model -> this.provider.removeModel(model).thenApply(removed -> removed
                        ? "Success: Removed model '" + model + "'. If the settings name it, it is registered again at the next start."
                        : "Error: '" + model + "' stays, because saved conversations were held with it."))
                .orElseGet(() -> CompletableFuture.completedFuture("Error: '" + wanted + "' is not registered.")));
    }
}
