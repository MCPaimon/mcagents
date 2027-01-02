package io.github.mcpaimon.mcagents.common;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.common.log.LogDraft;

import java.util.List;
import java.util.Locale;

/** Says what a change of the AI settings of an account writes to the log. */
public final class AgentLogEntries {

    private AgentLogEntries() {
    }

    /**
     * Describes a call of the storage.
     *
     * @param method    The function of the storage.
     * @param arguments What it was called with.
     * @param answer    What it answered; null when it answered nothing or failed.
     * @return What changed, or null when the call only reads.
     */
    public static LogDraft describe(String method, Object[] arguments, Object answer) {
        return switch (method) {
            case "addModel" -> LogDraft.audit("model.added").with("model", arguments[1]);
            case "removeModel" -> LogDraft.audit("model.removed").with("model", arguments[1]).with("result", refused(answer));
            // Never the key itself, not even encrypted.
            case "saveKey" -> of(arguments[2] == null || arguments[2].toString().isBlank() ? "key.removed" : "key.saved", arguments);
            case "selectModel" -> of("model.selected", arguments).with("model", arguments[2]);
            case "saveMode" -> of("mode.changed", arguments).with("mode", lower(arguments[1]));
            case "saveLimit" -> of("limit.changed", arguments).with("limit", lower(arguments[1])).with("amount", arguments[2]);
            // Never what was said, only what it cost.
            case "addLog" -> LogDraft.activity("conversation.saved").account((Account) arguments[0]).with("model", arguments[2])
                    .with("tokens", arguments[4]);
            case "addPrompt" -> of("prompt.saved", arguments).with("prompt", ((SavedPrompt) arguments[1]).id());
            case "updatePromptTools" -> of("prompt.tools_changed", arguments).with("prompt", arguments[1])
                    .with("tools", String.join(", ", ((List<?>) arguments[2]).stream().map(String::valueOf).toList()))
                    .with("result", refused(answer));
            // Never the text of a prompt.
            case "updatePrompt" -> of("prompt.changed", arguments).with("prompt", ((SavedPrompt) arguments[1]).id())
                    .with("tools", String.join(", ", ((SavedPrompt) arguments[1]).tools())).with("result", refused(answer));
            case "deletePrompt" -> of("prompt.deleted", arguments).with("prompt", arguments[1]).with("result", refused(answer));
            default -> null;
        };
    }

    private static String refused(Object answer) {
        return Boolean.FALSE.equals(answer) ? "refused" : null;
    }

    private static LogDraft of(String type, Object[] arguments) {
        return LogDraft.audit(type).account((Account) arguments[0]);
    }

    private static String lower(Object value) {
        return value == null ? null : value.toString().toLowerCase(Locale.ROOT);
    }
}
