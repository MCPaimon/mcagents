package io.github.mcpaimon.mcagents.common.client;

import io.github.mcengine.mclibs.common.http.HttpTransport;
import io.github.mcengine.mclibs.common.http.JdkHttpTransport;
import io.github.mcengine.mclibs.common.http.RestClient;
import io.github.mcengine.mclibs.common.json.JsonNode;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.common.AiPlatforms.Target;
import io.github.mcpaimon.mcagents.common.ProviderSettings;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

/**
 * Finds out whether a model answers with text, so nobody chooses one that makes pictures, videos or sound.
 * OpenRouter says it. Any other service does not, so the model has to answer a short message.
 */
public final class TextModels {

    private static final Duration LIMIT = Duration.ofSeconds(20);
    private static final int MAX_LENGTH = 200;
    private static final Pattern NAME = Pattern.compile("[~a-z0-9][a-z0-9._-]*/[a-z0-9][a-z0-9._-]*(:[a-z0-9._-]+)?");
    /** The routers of OpenRouter pick a model by the request, and a request for text gets one that writes. */
    private static final String ROUTERS = "openrouter/";

    private final RestClient openRouter;
    private final ModelClient models;

    /**
     * Creates the check.
     *
     * @param models Sends the short message.
     */
    public TextModels(ModelClient models) {
        this(models, new JdkHttpTransport(LIMIT));
    }

    TextModels(ModelClient models, HttpTransport transport) {
        this.models = models;
        this.openRouter = new RestClient(transport, ProviderSettings.DEFAULT_URL, "MCAgents", Map::of);
    }

    /**
     * Checks a model.
     *
     * @param target The model and its provider.
     * @param key    The key of who chooses it, blank when there is none. Only a provider that is not
     *               OpenRouter gets it.
     * @return A future holding the model as it is stored. It fails, with a reason for the person, when the
     *         model does not exist, does not write text, or could not be checked.
     */
    public CompletableFuture<String> check(Target target, String key) {
        String model = target.model().trim();
        if (model.isEmpty() || model.length() > MAX_LENGTH || model.chars().anyMatch(Character::isWhitespace)) {
            return refused("That is not the name of a model.");
        }
        return ProviderSettings.DEFAULT_URL.equals(target.platform().url())
                ? listed(model.toLowerCase(Locale.ROOT)) : answering(target, model, key);
    }

    private CompletableFuture<String> listed(String model) {
        if (!NAME.matcher(model).matches()) {
            return refused("A model of OpenRouter is written as on openrouter.ai, such as deepseek/deepseek-v4-flash.");
        }
        return RestClient.optional(this.openRouter.getJson("/model/" + model))
                .exceptionallyCompose(error -> refused("OpenRouter could not be asked about the model. Try again later. " + ErrorText.of(error)))
                .thenCompose(found -> found.isEmpty() ? refused("OpenRouter has no model named " + model + ".")
                        : writesText(model, found.get()) ? CompletableFuture.completedFuture(model)
                        : refused(model + " is not a text model, so it cannot answer you."));
    }

    private static boolean writesText(String model, JsonNode found) {
        List<String> made = found.get("data").get("architecture").get("output_modalities").elements().stream()
                .map(JsonNode::text).toList();
        return made.contains("text") && (made.size() == 1 || model.startsWith(ROUTERS));
    }

    private CompletableFuture<String> answering(Target target, String model, String key) {
        String provider = target.platform().name();
        if (key.isBlank()) {
            return refused("The model is tried once with your key, so store one first: /agents token set " + provider
                    + ", or /agents server token set " + provider + " for the server.");
        }
        ModelAccess access = new ModelAccess(target.platform().url(), model, key, () -> CompletableFuture.completedFuture(key), "");
        return this.models.answer(access, "Say OK.", "")
                .exceptionallyCompose(error -> refused(model + " of " + provider + " did not answer a short message, so it is not a "
                        + "text model or does not work. " + ErrorText.of(error)))
                .thenCompose(reply -> reply.data() == null || reply.data().isBlank()
                        ? refused(model + " of " + provider + " did not write anything, so it is not a text model.")
                        : CompletableFuture.completedFuture(model));
    }

    private static <T> CompletableFuture<T> refused(String reason) {
        return CompletableFuture.failedFuture(new IllegalArgumentException(reason));
    }
}
