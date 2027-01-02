package io.github.mcpaimon.mcagents.common.account;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.AiPlatforms;
import io.github.mcpaimon.mcagents.common.client.TextModels;

import java.util.concurrent.CompletableFuture;

/** Lets an account choose any text model, also one nobody on this server used before. */
public final class ModelChoice {

    private final AccountStore accounts;
    private final AiPlatforms platforms;
    private final TextModels models;

    /**
     * Creates the choice.
     *
     * @param accounts  Where it is kept.
     * @param platforms The provider of each model.
     * @param models    Tells whether a model writes text.
     */
    public ModelChoice(AccountStore accounts, AiPlatforms platforms, TextModels models) {
        this.accounts = accounts;
        this.platforms = platforms;
        this.models = models;
    }

    /**
     * Checks a model and makes it answer an account.
     *
     * @param caller  The account, whose own key is used when the provider has to be asked.
     * @param written The model as the person wrote it.
     * @return A future holding the name of the model as it is stored. It fails, with a reason for the person,
     *         when it is not a text model; the earlier choice stays then.
     */
    public CompletableFuture<String> choose(ToolCaller caller, String written) {
        return this.platforms.resolve(written.trim()).thenCompose(target ->
                this.accounts.storedKey(caller, target.platform()).thenCompose(key -> this.models.check(target, key))
                        .thenApply(model -> AiPlatforms.name(target.platform(), model)))
                .thenCompose(name -> this.platforms.models()
                        .thenCompose(known -> known.contains(name) ? CompletableFuture.<Void>completedFuture(null)
                                : this.platforms.addModel(name))
                        .thenCompose(added -> this.accounts.selectModel(caller, name)).thenApply(saved -> name));
    }
}
