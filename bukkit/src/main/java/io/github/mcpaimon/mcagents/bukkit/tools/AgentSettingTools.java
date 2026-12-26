package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.FunctionTool;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.api.database.AiPlatform;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.tools.ToolAccess;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/** The tools for what a player chooses about the AI, and for the AI providers. */
final class AgentSettingTools {

    private static final String CATEGORY = "account_management";
    private static final String NO_ARGUMENTS = "{\"type\":\"object\",\"properties\":{}}";

    private final MCAgentsProvider provider;

    private AgentSettingTools(MCAgentsProvider provider) {
        this.provider = provider;
    }

    static List<AgentTool> create(MCAgentsProvider provider) {
        AgentSettingTools tools = new AgentSettingTools(provider);
        String modes = Arrays.stream(AgentMode.values()).map(AgentMode::key).collect(Collectors.joining("\",\"", "\"", "\""));
        return List.of(
                new FunctionTool("get_ai_settings",
                        "Shows the agent mode and the AI model of the caller, the AI providers, and every model they can choose.",
                        NO_ARGUMENTS, CATEGORY, ToolAccess.defaultPermission("get_ai_settings"), false,
                        (arguments, caller) -> tools.show(caller)),
                // Confirmed, so a text the AI reads cannot make it lift its own check.
                new FunctionTool("set_agent_mode",
                        "Sets how often the caller is asked before the AI uses a tool. agentic: never. filter: before a dangerous "
                                + "tool. manual: before every tool. Use it only when the caller asked for it.",
                        "{\"type\":\"object\",\"properties\":{\"mode\":{\"type\":\"string\",\"enum\":[" + modes + "]}},\"required\":[\"mode\"]}",
                        CATEGORY, Permissions.COMMAND_MODE, true, tools::mode),
                new FunctionTool("select_model",
                        "Sets the AI model that answers the caller. The model must be one get_ai_settings lists.",
                        "{\"type\":\"object\",\"properties\":{\"model\":{\"type\":\"string\"}},\"required\":[\"model\"]}",
                        CATEGORY, Permissions.COMMAND_MODEL, false, tools::model),
                new FunctionTool("add_provider",
                        "Adds an AI provider for the whole server: a service whose API speaks chat completions as OpenAI does. Give its "
                                + "base address without '/chat/completions'. After it, add a model with create_model as "
                                + "'{name}:{model}' and ask for a key with set_token. Never guess an address: API keys are sent to it.",
                        "{\"type\":\"object\",\"properties\":{\"name\":{\"type\":\"string\",\"description\":\"a-z, 0-9 and -\"},"
                                + "\"url\":{\"type\":\"string\",\"description\":\"Such as https://api.openai.com/v1\"}},\"required\":[\"name\",\"url\"]}",
                        CATEGORY, Permissions.ADMIN_PROVIDER, true, tools::add));
    }

    private CompletableFuture<String> show(ToolCaller caller) {
        return this.provider.mode(caller).thenCompose(mode -> this.provider.resolveCredential(caller).thenCompose(credential ->
                this.provider.providers().thenCompose(providers -> this.provider.models().thenApply(models ->
                        "Mode: " + mode.key()
                                + "\nModel: " + credential.map(found -> found.model() + (found.hasKey() ? "" : " (no API key stored for it)")).orElse("none")
                                + "\nProviders: " + providers.stream().map(AiPlatform::name).collect(Collectors.joining(", "))
                                + "\nModels: " + String.join(", ", models)))));
    }

    private CompletableFuture<String> mode(Map<String, Object> arguments, ToolCaller caller) {
        Optional<AgentMode> mode = AgentMode.of(ToolArguments.text(arguments, "mode"));
        return mode.isEmpty() ? CompletableFuture.completedFuture("Error: There is no such mode.")
                : this.provider.selectMode(caller, mode.get()).thenApply(saved ->
                        "The mode is now " + mode.get().key() + ". It counts from the next message.");
    }

    private CompletableFuture<String> model(Map<String, Object> arguments, ToolCaller caller) {
        String wanted = ToolArguments.text(arguments, "model");
        return this.provider.models().thenCompose(models -> {
            Optional<String> model = models.stream().filter(wanted::equalsIgnoreCase).findFirst();
            return model.isEmpty() ? CompletableFuture.completedFuture("Error: '" + wanted + "' is not registered.")
                    : this.provider.selectModel(caller, model.get()).thenApply(saved ->
                            "The model is now " + model.get() + ". It counts from the next message.");
        });
    }

    private CompletableFuture<String> add(Map<String, Object> arguments, ToolCaller caller) {
        Optional<String> denial = AdminAccess.denial(caller, Permissions.ADMIN_PROVIDER, "add AI providers");
        if (denial.isPresent()) {
            return CompletableFuture.completedFuture(denial.get());
        }
        String name = ToolArguments.text(arguments, "name");
        return this.provider.addProvider(name, ToolArguments.text(arguments, "url"))
                .thenApply(added -> "The provider '" + name + "' was added. It has no models and nobody has a key for it yet.");
    }
}
