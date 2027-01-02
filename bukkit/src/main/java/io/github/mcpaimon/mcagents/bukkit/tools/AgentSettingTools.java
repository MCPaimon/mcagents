package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.FunctionTool;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.api.database.AgentLimit;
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
    private static final String UNLIMIT = "unlimit";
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
                        "Shows the agent mode, the agent limits and the AI model of the caller, the AI providers, and some models they can choose.",
                        NO_ARGUMENTS, CATEGORY, ToolAccess.defaultPermission("get_ai_settings"), false,
                        (arguments, caller) -> tools.show(caller)),
                // Confirmed, so a text the AI reads cannot make it lift its own check.
                new FunctionTool("set_agent_mode",
                        "Sets how often the caller is asked before the AI uses a tool. agentic: never. filter: before a dangerous "
                                + "tool. manual: before every tool. Use it only when the caller asked for it.",
                        "{\"type\":\"object\",\"properties\":{\"mode\":{\"type\":\"string\",\"enum\":[" + modes + "]}},\"required\":[\"mode\"]}",
                        CATEGORY, Permissions.COMMAND_MODE, true, tools::mode),
                limit("set_slaves", "Sets how many slaves the master of the caller may use at the same time; 0 lets the master do the "
                        + "work itself.", AgentLimit.SLAVES, Permissions.COMMAND_SLAVE, tools),
                limit("set_iterations", "Sets how many rounds an agent of the caller may take for one message.",
                        AgentLimit.ITERATIONS, Permissions.COMMAND_ITERATIONS, tools),
                new FunctionTool("select_model",
                        "Sets the AI model that answers the caller. Any text model works: one of OpenRouter as OpenRouter writes it, such as "
                                + "'deepseek/deepseek-v4-flash', one of another provider as '{provider}:{model}'. Models for pictures, video or "
                                + "sound are refused. Never invent a name; ask the caller.",
                        "{\"type\":\"object\",\"properties\":{\"model\":{\"type\":\"string\"}},\"required\":[\"model\"]}",
                        CATEGORY, Permissions.COMMAND_MODEL, false, tools::model),
                new FunctionTool("add_provider",
                        "Adds an AI provider for the whole server: a service whose API speaks chat completions as OpenAI does. Give its "
                                + "base address without '/chat/completions'. After it, ask for a key with "
                                + "set_token and choose a model with select_model as '{name}:{model}'. Never guess an address: API keys are sent to it.",
                        "{\"type\":\"object\",\"properties\":{\"name\":{\"type\":\"string\",\"description\":\"a-z, 0-9 and -\"},"
                                + "\"url\":{\"type\":\"string\",\"description\":\"Such as https://api.openai.com/v1\"}},\"required\":[\"name\",\"url\"]}",
                        CATEGORY, Permissions.ADMIN_PROVIDER, true, tools::add));
    }

    private CompletableFuture<String> show(ToolCaller caller) {
        return this.provider.mode(caller).thenCombine(this.provider.limits(caller), (mode, limits) -> "Mode: " + mode.key()
                + "\nSlaves: " + amount(limits.get(AgentLimit.SLAVES)) + "\nIterations: " + amount(limits.get(AgentLimit.ITERATIONS)))
                .thenCompose(chosen -> this.provider.resolveCredential(caller).thenCompose(credential ->
                this.provider.providers().thenCompose(providers -> this.provider.models().thenApply(models ->
                        chosen
                                + "\nModel: " + credential.map(found -> found.model() + (found.hasKey() ? "" : " (no API key stored for it)")).orElse("none")
                                + "\nProviders: " + providers.stream().map(AiPlatform::name).collect(Collectors.joining(", "))
                                + "\nSome models: " + String.join(", ", models)))));
    }

    private CompletableFuture<String> mode(Map<String, Object> arguments, ToolCaller caller) {
        Optional<AgentMode> mode = AgentMode.of(ToolArguments.text(arguments, "mode"));
        return mode.isEmpty() ? CompletableFuture.completedFuture("Error: There is no such mode.")
                : this.provider.selectMode(caller, mode.get()).thenApply(saved ->
                        "The mode is now " + mode.get().key() + ". It counts from the next message.");
    }

    /** Confirmed, because a higher limit spends more tokens of the caller. */
    private static AgentTool limit(String name, String description, AgentLimit limit, String permission, AgentSettingTools tools) {
        return new FunctionTool(name, description + " Unlimited can use up every token of the caller, so tell them. Use it only "
                + "when the caller asked for it.",
                "{\"type\":\"object\",\"properties\":{\"amount\":{\"type\":\"string\",\"description\":\"" + limit.least() + " to "
                        + limit.most() + ", or unlimit\"}},\"required\":[\"amount\"]}",
                CATEGORY, permission, true, (arguments, caller) -> tools.limit(limit, ToolArguments.text(arguments, "amount"), caller));
    }

    private CompletableFuture<String> limit(AgentLimit limit, String written, ToolCaller caller) {
        int amount = written.equalsIgnoreCase(UNLIMIT) ? AgentLimit.UNLIMITED : written.matches("\\d{1,9}") ? Integer.parseInt(written) : -1;
        return this.provider.selectLimit(caller, limit, amount).thenApply(saved ->
                limit.key() + " is now " + amount(amount) + ". It counts from the next message.");
    }

    private static String amount(int amount) {
        return amount == AgentLimit.UNLIMITED ? UNLIMIT : String.valueOf(amount);
    }

    private CompletableFuture<String> model(Map<String, Object> arguments, ToolCaller caller) {
        return this.provider.selectModel(caller, ToolArguments.text(arguments, "model")).handle((model, error) -> error == null
                ? "The model is now " + model + ". It counts from the next message."
                : "Error: The model stays as it was. " + ErrorText.of(error));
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
