package io.github.mcpaimon.mcagents.common.account;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.api.database.AgentDatabase;
import io.github.mcpaimon.mcagents.common.OpenRouterPlatform;
import io.github.mcpaimon.mcagents.common.database.JdbcAgentDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.security.Provider;
import java.security.Security;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A key only ever reaches the database encrypted. */
class AccountStoreTest {

    @TempDir
    File folder;

    private final UUID uuid = UUID.randomUUID();
    private final ToolCaller player = ToolCaller.player(this.uuid);
    private final Account account = new Account("player", this.uuid);
    private AgentDatabase database;
    private OpenRouterPlatform platform;
    private AccountStore accounts;

    @BeforeEach
    void open() {
        this.database = JdbcAgentDatabase.sqlite(new File(this.folder, "agents.db"));
        this.platform = new OpenRouterPlatform(this.database);
        this.accounts = new AccountStore(this.database, new TokenCipher("a secret", Logger.getLogger("test")),
                this.platform, "a/default");
    }

    @AfterEach
    void close() {
        this.database.close().join();
    }

    private Optional<String> inDatabase() {
        return this.database.key(this.account, this.platform.id().join()).join();
    }

    @Test
    void aKeyIsStoredEncryptedAndReadBack() {
        this.accounts.saveKey(this.player, "sk-or-mine").join();
        assertFalse(inDatabase().orElseThrow().contains("sk-or-mine"));
        assertEquals("sk-or-mine", this.accounts.storedKey(this.player).join());
    }

    @Test
    void aKeyThatCannotBeEncryptedIsNotStored() {
        Provider aes = Security.getProvider("SunJCE");
        Security.removeProvider("SunJCE");
        try {
            assertThrows(CompletionException.class, () -> this.accounts.saveKey(this.player, "sk-or-mine").join());
        } finally {
            Security.addProvider(aes);
        }
        assertEquals(Optional.empty(), inDatabase());
    }

    @Test
    void aStoredValueThatCannotBeDecryptedIsNoKey() {
        this.database.saveKey(this.account, this.platform.id().join(), "sk-or-plain").join();
        assertEquals("", this.accounts.storedKey(this.player).join());
    }

    @Test
    void aCipherNeedsASecret() {
        assertThrows(IllegalArgumentException.class, () -> new TokenCipher(" ", Logger.getLogger("test")));
    }
}
