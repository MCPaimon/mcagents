package io.github.mcpaimon.mcagents.common;

import io.github.mcengine.mclibs.common.central.config.CentralUrlPolicy;
import io.github.mcpaimon.mcagents.api.database.AgentDatabase;
import io.github.mcpaimon.mcagents.api.database.AiPlatform;
import io.github.mcpaimon.mcagents.api.database.SelectedModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

/**
 * The AI providers and their models. A model is named {@code {provider}:{model}}, and one of OpenRouter
 * just {@code {model}}.
 */
public final class AiPlatforms {

    /**
     * A model and the provider it belongs to.
     *
     * @param platform The provider.
     * @param model    The model as the provider names it.
     */
    public record Target(AiPlatform platform, String model) {
    }

    private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9-]{0,31}");

    private final AgentDatabase database;
    private final String openRouterUrl;
    private volatile List<AiPlatform> known = List.of();

    /**
     * Creates the providers.
     *
     * @param database      Where they and their models are kept.
     * @param openRouterUrl Where calls to OpenRouter go, whatever is stored for it.
     */
    public AiPlatforms(AgentDatabase database, String openRouterUrl) {
        this.database = database;
        this.openRouterUrl = openRouterUrl;
    }

    /** {@return a future holding every provider, OpenRouter among them} */
    public CompletableFuture<List<AiPlatform>> all() {
        return this.database.platformId(AiPlatform.OPENROUTER, ProviderSettings.DEFAULT_URL)
                .thenCompose(id -> this.database.platforms())
                .thenApply(stored -> this.known = stored.stream().map(platform -> platform.isOpenRouter()
                        ? new AiPlatform(platform.id(), platform.name(), this.openRouterUrl) : platform).toList());
    }

    /**
     * Finds a provider.
     *
     * @param name The name; blank for OpenRouter.
     * @return A future holding the provider. It fails when there is none.
     */
    public CompletableFuture<AiPlatform> named(String name) {
        String wanted = name.isBlank() ? AiPlatform.OPENROUTER : name.trim().toLowerCase(Locale.ROOT);
        return find(wanted).thenApply(found -> found.orElseThrow(
                () -> new IllegalArgumentException("There is no AI provider named '" + wanted + "'.")));
    }

    /** Another server may have added one, so a name that is not known is looked up again. */
    private CompletableFuture<Optional<AiPlatform>> find(String name) {
        Optional<AiPlatform> found = in(this.known, name);
        return found.isPresent() ? CompletableFuture.completedFuture(found) : all().thenApply(read -> in(read, name));
    }

    private static Optional<AiPlatform> in(List<AiPlatform> platforms, String name) {
        return platforms.stream().filter(platform -> platform.name().equals(name)).findFirst();
    }

    /**
     * Adds a provider. An existing one keeps its address, because people stored keys for it.
     *
     * @param name The name people type.
     * @param url  The base address of an API that speaks chat completions, as OpenAI does.
     * @return A future that completes once it is stored. It fails when the name is taken or not allowed, or
     *         the address is not https; http is allowed to this machine only.
     */
    public CompletableFuture<Void> add(String name, String url) {
        String wanted = name.trim().toLowerCase(Locale.ROOT);
        String address = url.trim().replaceAll("/+$", "");
        if (!NAME.matcher(wanted).matches()) {
            return refused("A provider name has 1 to 32 characters of a-z, 0-9 and -.");
        }
        if (CentralUrlPolicy.problem(address).isPresent()) {
            return refused("The address must be a full https address. Plain http works only for this machine.");
        }
        return all().thenCompose(platforms -> in(platforms, wanted).isPresent()
                ? refused("There is already an AI provider named '" + wanted + "'.")
                : this.database.platformId(wanted, address).thenCompose(id -> all()).thenApply(read -> null));
    }

    private static CompletableFuture<Void> refused(String reason) {
        return CompletableFuture.failedFuture(new IllegalArgumentException(reason));
    }

    /**
     * Finds the provider a model belongs to.
     *
     * @param name {@code {provider}:{model}}, or {@code {model}} for OpenRouter.
     * @return A future holding both. A name whose first part is no provider belongs to OpenRouter.
     */
    public CompletableFuture<Target> resolve(String name) {
        int end = name.indexOf(':');
        // The part after a colon of an OpenRouter model, as in "a/b:free", follows a slash.
        if (end < 1 || name.lastIndexOf('/', end) >= 0) {
            return named("").thenApply(platform -> new Target(platform, name));
        }
        return find(name.substring(0, end).toLowerCase(Locale.ROOT)).thenCompose(found -> found.isPresent()
                ? CompletableFuture.completedFuture(new Target(found.get(), name.substring(end + 1)))
                : named("").thenApply(platform -> new Target(platform, name)));
    }

    /**
     * Names a model an account chose.
     *
     * @param selected The model.
     * @return A future holding the name {@link #resolve} reads.
     */
    public CompletableFuture<String> name(SelectedModel selected) {
        Optional<AiPlatform> found = of(this.known, selected);
        return (found.isPresent() ? CompletableFuture.completedFuture(found) : all().thenApply(read -> of(read, selected)))
                .thenApply(platform -> name(platform.orElseThrow(), selected.model()));
    }

    private static Optional<AiPlatform> of(List<AiPlatform> platforms, SelectedModel selected) {
        return platforms.stream().filter(platform -> platform.id() == selected.platformId()).findFirst();
    }

    private static String name(AiPlatform platform, String model) {
        return platform.isOpenRouter() ? model : platform.name() + ":" + model;
    }

    /**
     * Registers a model, so accounts can choose it.
     *
     * @param name The model, as {@link #resolve} reads it.
     * @return A future that completes once it is stored.
     */
    public CompletableFuture<Void> addModel(String name) {
        return resolve(name).thenCompose(target -> this.database.addModel(target.platform().id(), target.model()));
    }

    /**
     * Removes a model, so nobody can choose it any more.
     *
     * @param name The model, as {@link #resolve} reads it.
     * @return A future holding false when it is not registered, or a saved conversation names it.
     */
    public CompletableFuture<Boolean> removeModel(String name) {
        return resolve(name).thenCompose(target -> this.database.removeModel(target.platform().id(), target.model()));
    }

    /** {@return a future holding the name of every registered model} */
    public CompletableFuture<List<String>> models() {
        return all().thenCompose(platforms -> {
            List<CompletableFuture<List<String>>> reads = platforms.stream().map(platform -> this.database.models(platform.id())
                    .thenApply(models -> models.stream().map(model -> name(platform, model)).toList())).toList();
            return CompletableFuture.allOf(reads.toArray(CompletableFuture[]::new)).thenApply(done -> {
                List<String> names = new ArrayList<>();
                reads.forEach(read -> names.addAll(read.join()));
                return List.copyOf(names);
            });
        });
    }
}
