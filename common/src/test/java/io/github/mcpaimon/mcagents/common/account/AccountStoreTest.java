package io.github.mcpaimon.mcagents.common.account;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.api.database.AgentDatabase;
import io.github.mcpaimon.mcagents.api.database.AgentLimit;
import io.github.mcpaimon.mcagents.api.database.AiPlatform;
import io.github.mcpaimon.mcagents.common.AiPlatforms;
import io.github.mcpaimon.mcagents.common.database.JdbcAgentDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.security.Provider;
import java.security.Security;
import java.util.Base64;
import java.util.List;
import java.util.Map;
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
    private AiPlatforms platforms;
    private AiPlatform platform;
    private AccountStore accounts;

    @BeforeEach
    void open() {
        this.database = JdbcAgentDatabase.sqlite(new File(this.folder, "agents.db"));
        this.platforms = new AiPlatforms(this.database, "https://openrouter.ai/api/v1");
        this.platform = this.platforms.named("").join();
        this.accounts = new AccountStore(this.database, new TokenCipher("a secret", Logger.getLogger("test")),
                this.platforms, "a/default", 5);
    }

    @AfterEach
    void close() {
        this.database.close().join();
    }

    private Optional<String> inDatabase() {
        return this.database.key(this.account, this.platform.id()).join();
    }

    @Test
    void aKeyIsStoredEncryptedAndReadBack() {
        this.accounts.saveKey(this.player, "", "sk-or-mine").join();
        assertFalse(inDatabase().orElseThrow().contains("sk-or-mine"));
        assertEquals("sk-or-mine", this.accounts.storedKey(this.player, this.platform).join());
    }

    @Test
    void aKeyThatCannotBeEncryptedIsNotStored() {
        Provider aes = Security.getProvider("SunJCE");
        Security.removeProvider("SunJCE");
        try {
            assertThrows(CompletionException.class, () -> this.accounts.saveKey(this.player, "", "sk-or-mine").join());
        } finally {
            Security.addProvider(aes);
        }
        assertEquals(Optional.empty(), inDatabase());
    }

    @Test
    void aStoredValueThatCannotBeDecryptedIsNoKey() {
        this.database.saveKey(this.account, this.platform.id(), "sk-or-plain").join();
        assertEquals("", this.accounts.storedKey(this.player, this.platform).join());
    }

    @Test
    void aValueCopiedToAnotherAccountIsNoKeyThere() {
        this.accounts.saveKey(this.player, "", "sk-or-mine").join();
        UUID thief = UUID.randomUUID();
        this.database.saveKey(new Account("player", thief), this.platform.id(), inDatabase().orElseThrow()).join();
        assertEquals("", this.accounts.storedKey(ToolCaller.player(thief), this.platform).join());
    }

    @Test
    void anInvisibleCharacterIsRefusedWithoutShowingTheKey() {
        CompletionException refused = assertThrows(CompletionException.class,
                () -> this.accounts.saveKey(this.player, "", "sk-or-mine\u200B").join());
        assertFalse(refused.getMessage().contains("sk-or-mine"));
        assertEquals(Optional.empty(), inDatabase());
    }

    @Test
    void eachProviderHasItsOwnKeyAndModels() {
        this.platforms.add("openai", "https://api.openai.com/v1").join();
        AiPlatform other = this.platforms.named("openai").join();
        this.accounts.saveKey(this.player, "openai", "sk-other").join();
        assertEquals("", this.accounts.storedKey(this.player, this.platform).join());
        assertEquals("sk-other", this.accounts.storedKey(this.player, other).join());

        assertEquals("a/default", this.accounts.model(this.player).join());
        this.platforms.addModel("openai:gpt-5").join();
        this.accounts.selectModel(this.player, "openai:gpt-5").join();
        assertEquals("openai:gpt-5", this.accounts.model(this.player).join());
        this.accounts.log(this.player, "openai:gpt-5", "text", 1).join();
    }

    @Test
    void aPlayerStartsWithoutSlavesAndKeepsWhatTheyChoose() {
        assertEquals(Map.of(AgentLimit.SLAVES, 0, AgentLimit.ITERATIONS, 5), this.accounts.limits(this.player).join());
        this.accounts.saveLimit(this.player, AgentLimit.SLAVES, 3).join();
        assertEquals(Map.of(AgentLimit.SLAVES, 3, AgentLimit.ITERATIONS, 5), this.accounts.limits(this.player).join());
        assertThrows(RuntimeException.class, () -> this.accounts.saveLimit(this.player, AgentLimit.SLAVES, 11).join());
        assertThrows(RuntimeException.class, () -> this.accounts.saveLimit(ToolCaller.SERVER, AgentLimit.SLAVES, 1).join());
    }

    @Test
    void aSecretWorksOnEveryServerThatHasIt() {
        for (String secret : List.of("a secret", Base64.getEncoder().encodeToString(new byte[32]))) {
            String stored = new TokenCipher(secret, Logger.getLogger("test")).encrypt("sk-or-mine", this.account, 1);
            assertEquals("sk-or-mine", new TokenCipher(secret, Logger.getLogger("test")).decrypt(stored, this.account, 1));
            assertEquals("", new TokenCipher("other", Logger.getLogger("test")).decrypt(stored, this.account, 1));
        }
    }

    @Test
    void aKeyInATextIsHidden() {
        assertEquals("my key is sk-...cdef, ok", ApiKeys.mask("my key is sk-or-v1-0123456789abcdef, ok"));
    }

    @Test
    void aCipherNeedsASecret() {
        assertThrows(IllegalArgumentException.class, () -> new TokenCipher(" ", Logger.getLogger("test")));
    }
}
