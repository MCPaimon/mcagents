package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcpaimon.mcagents.bukkit.event.ChangeTokenEvent;
import io.github.mcpaimon.mcagents.bukkit.event.SetTokenEvent;
import io.github.mcpaimon.mcagents.bukkit.event.TokenActionEvent;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Stores an account's API key. The AI sees it as two tools, {@code set_token}
 * and {@code change_token}, each with a permission and an event of its own.
 */
final class SaveTokenTool extends TokenTool {

    @FunctionalInterface
    private interface EventFactory {
        TokenActionEvent create(ToolCaller caller, ToolCaller target, String key);
    }

    private final MCAgentsProvider provider;
    private final String verb;
    private final String done;
    private final String keyArgument;
    private final EventFactory events;

    private SaveTokenTool(MCAgentsProvider provider, String verb, String done, String keyArgument, EventFactory events) {
        super(verb);
        this.provider = provider;
        this.verb = verb;
        this.done = done;
        this.keyArgument = keyArgument;
        this.events = events;
    }

    static SaveTokenTool set(MCAgentsProvider provider) {
        return new SaveTokenTool(provider, "set", "set", "token", SetTokenEvent::new);
    }

    static SaveTokenTool change(MCAgentsProvider provider) {
        return new SaveTokenTool(provider, "change", "updated", "newToken", ChangeTokenEvent::new);
    }

    @Override
    public String getName() {
        return this.verb + "_token";
    }

    @Override
    public String getDescription() {
        return Character.toUpperCase(this.verb.charAt(0)) + this.verb.substring(1)
                + "s the account's OpenRouter API token. Can optionally specify 'targetAccountType' and 'targetAccountUuid' to "
                + this.verb + " for another entity like a clan. "
                + "Never ask a person for their key: tell them to type /agents token set, which keeps it out of this chat.";
    }

    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"" + this.keyArgument + "\": { \"type\": \"string\" },"
                + "    \"targetAccountType\": { \"type\": \"string\", \"description\": \"Optional. The account type to modify (e.g., player, guild, server). Defaults to current account if empty.\" },"
                + "    \"targetAccountUuid\": { \"type\": \"string\", \"description\": \"Optional. The UUID of the target account. Defaults to current account if empty.\" }"
                + "  },"
                + "  \"required\": [\"" + this.keyArgument + "\"]"
                + "}";
    }

    @Override
    public boolean needsConfirmation() {
        return true;
    }

    @Override
    Optional<String> missingArgument(Map<String, Object> arguments) {
        return key(arguments).isEmpty() ? Optional.of(this.keyArgument) : Optional.empty();
    }

    @Override
    TokenActionEvent event(ToolCaller caller, ToolCaller target, Map<String, Object> arguments) {
        return this.events.create(caller, target, key(arguments));
    }

    @Override
    CompletableFuture<String> run(ToolCaller caller, ToolCaller target, Map<String, Object> arguments) {
        return this.provider.saveKey(target, key(arguments)).thenApply(saved ->
                "Success. The OpenRouter token has been " + this.done + " for account type [" + target.accountType() + "].");
    }

    private String key(Map<String, Object> arguments) {
        return ToolArguments.text(arguments, this.keyArgument);
    }
}
