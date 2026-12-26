package io.github.mcpaimon.mcagents.common.account;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.api.database.AiPlatform;
import io.github.mcpaimon.mcagents.common.AiPlatforms;

import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

/**
 * Decides whose API key and model a request runs on. Every account uses its own, and an operator uses
 * those of the server as long as the server has a key. Everything is read again for each request, so a
 * key another server changed counts at once.
 */
public final class Spending {

    private final AccountStore accounts;
    private final AiPlatforms platforms;
    private final Predicate<ToolCaller> operators;

    /**
     * Creates the rule.
     *
     * @param accounts  The key and the model of each account.
     * @param platforms The provider of each model.
     * @param operators Tells whether a caller is an operator of the server.
     */
    public Spending(AccountStore accounts, AiPlatforms platforms, Predicate<ToolCaller> operators) {
        this.accounts = accounts;
        this.platforms = platforms;
        this.operators = operators;
    }

    /**
     * Finds the key a caller spends.
     *
     * @param caller   The caller.
     * @param platform The provider that answers.
     * @return A future holding the key, blank when there is none. It fails when
     *         the storage cannot be read, so nobody is told to store a key again.
     */
    public CompletableFuture<String> key(ToolCaller caller, AiPlatform platform) {
        return !this.operators.test(caller) ? this.accounts.storedKey(caller, platform)
                : this.accounts.storedKey(ToolCaller.SERVER, platform).thenCompose(key -> key.isBlank()
                        ? this.accounts.storedKey(caller, platform) : CompletableFuture.completedFuture(key));
    }

    /**
     * Finds the model that answers a caller.
     *
     * @param caller The caller.
     * @return A future holding the model, that of the server for an operator when the server can pay for it.
     */
    public CompletableFuture<String> model(ToolCaller caller) {
        return !this.operators.test(caller) ? this.accounts.model(caller)
                : this.accounts.model(ToolCaller.SERVER).thenCompose(model -> isPaidByServer(model).thenCompose(paid -> paid
                        ? CompletableFuture.completedFuture(model) : this.accounts.model(caller)));
    }

    /**
     * Tells whether a caller has a key to spend, without showing it.
     *
     * @param caller   The caller.
     * @param platform The provider.
     * @return A future holding false when there is none. It fails when the storage
     *         cannot be read.
     */
    public CompletableFuture<Boolean> hasKey(ToolCaller caller, AiPlatform platform) {
        return key(caller, platform).thenApply(key -> !key.isBlank());
    }

    private CompletableFuture<Boolean> isPaidByServer(String model) {
        return model.isBlank() ? CompletableFuture.completedFuture(false)
                : this.platforms.resolve(model).thenCompose(target -> hasKey(ToolCaller.SERVER, target.platform()));
    }
}
