package io.github.mcpaimon.mcagents.common.account;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.account.AccountTypes;
import io.github.mcengine.mclibs.api.agent.ToolCaller;

import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/** Turns the caller of a request into the account its data is stored under. */
public final class Accounts {

    private Accounts() {
    }

    /**
     * Runs a storage call for a caller. A caller that names no type is a player.
     *
     * @param caller The caller.
     * @param call   The storage call.
     * @param <T>    The result type.
     * @return The call's future, failed when the caller is not a valid account.
     */
    public static <T> CompletableFuture<T> with(ToolCaller caller, Function<Account, CompletableFuture<T>> call) {
        Account account;
        try {
            String type = caller.accountType() == null || caller.accountType().isBlank()
                    ? AccountTypes.PLAYER : caller.accountType().trim().toLowerCase(Locale.ROOT);
            // There is one server account, whatever id a caller of that type names.
            String id = caller.isServer() ? ToolCaller.SERVER.accountUuid() : String.valueOf(caller.accountUuid());
            account = new Account(type, UUID.fromString(id.trim()));
        } catch (IllegalArgumentException e) {
            return CompletableFuture.failedFuture(e);
        }
        return call.apply(account);
    }
}
