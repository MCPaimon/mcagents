package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.bukkit.command.KeyQuestion;
import io.github.mcpaimon.mcagents.bukkit.event.ChangeTokenEvent;
import io.github.mcpaimon.mcagents.bukkit.event.SetTokenEvent;
import io.github.mcpaimon.mcagents.bukkit.event.TokenActionEvent;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;

/**
 * Has the caller type an API key and stores it for an account. The AI never sees the key, only whether
 * one was stored. It gets two tools, {@code set_token} and {@code change_token}, each with a
 * permission and an event of its own.
 */
final class SaveTokenTool extends TokenTool {

    private final KeyQuestion question;
    private final String verb;
    private final BiFunction<ToolCaller, ToolCaller, TokenActionEvent> events;

    private SaveTokenTool(KeyQuestion question, String verb, BiFunction<ToolCaller, ToolCaller, TokenActionEvent> events) {
        super(verb);
        this.question = question;
        this.verb = verb;
        this.events = events;
    }

    static SaveTokenTool set(KeyQuestion question) {
        return new SaveTokenTool(question, "set", SetTokenEvent::new);
    }

    static SaveTokenTool change(KeyQuestion question) {
        return new SaveTokenTool(question, "change", ChangeTokenEvent::new);
    }

    @Override
    public String getName() {
        return this.verb + "_token";
    }

    @Override
    public String getDescription() {
        return Character.toUpperCase(this.verb.charAt(0)) + this.verb.substring(1)
                + "s the account's API token for an AI provider. The game asks the person to type it where you do not see it, and tells you "
                + "whether it was saved. Never ask for a key yourself. Can optionally specify 'targetAccountType' and "
                + "'targetAccountUuid' to " + this.verb + " for another entity like a clan.";
    }

    @Override
    public String getParametersJsonSchema() {
        return "{"
                + "  \"type\": \"object\","
                + "  \"properties\": {"
                + "    \"targetAccountType\": { \"type\": \"string\", \"description\": \"Optional. The account type to modify (e.g., player, guild, server). Defaults to current account if empty.\" },"
                + "    \"targetAccountUuid\": { \"type\": \"string\", \"description\": \"Optional. The UUID of the target account. Defaults to current account if empty.\" },"
                + "    \"provider\": { \"type\": \"string\", \"description\": \"Optional. The AI provider the key is for. OpenRouter if empty.\" }"
                + "  }"
                + "}";
    }

    @Override
    TokenActionEvent event(ToolCaller caller, ToolCaller target, Map<String, Object> arguments) {
        return this.events.apply(caller, target);
    }

    @Override
    CompletableFuture<String> run(ToolCaller caller, ToolCaller target, String provider) {
        return this.question.ask(caller, target, provider).thenApply(saved -> saved
                ? "Success. The person typed the token for " + provider + " and it was saved for account type [" + target.accountType() + "]."
                + (KeyQuestion.isServerSetting(target, provider) ? " It counts after the server started again." : "")
                : "Failed: the person cancelled or did not answer in time. Nothing was changed.");
    }
}
