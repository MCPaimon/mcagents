package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.bukkit.settings.SecretQuestion;
import io.github.mcpaimon.mcagents.api.database.AiPlatform;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

/**
 * Has a person type an API key in the chat and stores it. The key reaches no other player, no log and
 * no AI.
 */
public final class KeyQuestion {

    /** Shorter than any key, so a word of an ordinary chat is not stored as one. */
    private static final int MIN_LENGTH = 16;
    private static final String SERVER_KEY = "agents.token";

    private final MCAgentsProvider provider;
    private final BiConsumer<String, Object> settings;

    /**
     * Creates the question.
     *
     * @param provider Stores the keys of accounts.
     * @param settings Saves a setting; the OpenRouter key of the server is one.
     */
    public KeyQuestion(MCAgentsProvider provider, BiConsumer<String, Object> settings) {
        this.provider = provider;
        this.settings = settings;
    }

    /**
     * Asks a person for a key.
     *
     * @param person Who types it.
     * @param target The account the key is for. {@link #isServerSetting Some} count after a restart.
     * @param provider The name of the AI provider; blank for OpenRouter.
     * @return A future holding whether a key was stored, so false when they cancelled or gave no
     *         answer. It fails when there is no such provider, they typed no key or it could not be stored.
     */
    public CompletableFuture<Boolean> ask(ToolCaller person, ToolCaller target, String provider) {
        if (nameOf(provider).equals(AiPlatform.OPENROUTER)) {
            return askFor(person, target, provider);
        }
        // Looked up first, so nobody types a key for a provider that is not there.
        return this.provider.hasKey(target, provider).thenCompose(known -> askFor(person, target, provider));
    }

    /**
     * Tells whether a key is a setting of the server, which counts after a restart.
     *
     * @param target   The account the key is for.
     * @param provider The name of the AI provider; blank for OpenRouter.
     * @return True for the OpenRouter key of the server.
     */
    public static boolean isServerSetting(ToolCaller target, String provider) {
        return target.isServer() && nameOf(provider).equals(AiPlatform.OPENROUTER);
    }

    /**
     * Names a provider.
     *
     * @param provider What was typed; blank for OpenRouter.
     * @return The name.
     */
    public static String nameOf(String provider) {
        return provider.isBlank() ? AiPlatform.OPENROUTER : provider.trim().toLowerCase(Locale.ROOT);
    }

    private CompletableFuture<Boolean> askFor(ToolCaller person, ToolCaller target, String provider) {
        String whose = person.equals(target) ? "your API key for " + nameOf(provider)
                : "the " + nameOf(provider) + " API key of " + target.accountType() + " " + target.accountUuid();
        return SecretQuestion.INSTANCE.ask(person, whose).thenCompose(answer -> {
            if (answer.isEmpty()) {
                return CompletableFuture.completedFuture(false);
            }
            if (answer.get().length() < MIN_LENGTH) {
                return CompletableFuture.failedFuture(new IllegalArgumentException("That is no API key, so nothing was saved."));
            }
            if (isServerSetting(target, provider)) {
                this.settings.accept(SERVER_KEY, answer.get());
                return CompletableFuture.completedFuture(true);
            }
            return this.provider.saveKey(target, provider, answer.get()).thenApply(saved -> true);
        });
    }
}
