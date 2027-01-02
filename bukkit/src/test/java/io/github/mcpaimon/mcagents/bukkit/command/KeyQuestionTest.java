package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.bukkit.settings.SecretQuestion;
import io.github.mcengine.mclibs.common.log.PluginLog;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.MCAgentsProviderFactory;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.common.prompt.PromptRegistry;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolConfirmations;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** A key typed in the chat is stored for the account it was asked for. */
@Timeout(20)
class KeyQuestionTest {

    private static final String KEY = "sk-or-v1-0123456789abcdef";

    @TempDir
    Path folder;

    private final UUID uuid = UUID.randomUUID();
    private final Player player = mock(Player.class);
    private MCAgentsProvider provider;
    private KeyQuestion question;

    @BeforeEach
    void open() {
        when(this.player.getUniqueId()).thenReturn(this.uuid);
        Logger logger = Logger.getLogger("test");
        this.provider = MCAgentsProviderFactory.create("sqlite", Map.of("file", this.folder.resolve("a.db").toString()),
                "a secret", new ProviderSettings(null, Map.of(), 1, 1),
                new ToolRegistry(logger, (caller, tool) -> true, tool -> { },
                        new ToolConfirmations((asked, code, lines) -> false)),
                new CategoryRegistry(logger, (id, description) -> { }),
                new PromptRegistry(logger, Optional::empty, prompt -> { }, id -> { }), caller -> "", caller -> false, logger, PluginLog.to(entry -> { }));
        this.question = new KeyQuestion(this.provider);
    }

    @AfterEach
    void close() {
        this.provider.close().join();
    }

    private void say(String text) {
        SecretQuestion.INSTANCE.onChat(new AsyncPlayerChatEvent(true, this.player, text, Set.of()));
    }

    private CompletableFuture<Boolean> ask(ToolCaller target) {
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.getPlayer(this.uuid)).thenReturn(this.player);
            return this.question.ask(ToolCaller.player(this.uuid), target, "");
        }
    }

    private boolean hasKey() {
        return this.provider.hasKey(ToolCaller.player(this.uuid), "").join();
    }

    @Test
    void aTypedKeyIsStored() {
        CompletableFuture<Boolean> saved = ask(ToolCaller.player(this.uuid));
        say(KEY);
        assertTrue(saved.join());
        assertTrue(hasKey());
        assertEquals("", this.provider.token(), "the key of a player is not the one of the server");
    }

    @Test
    void anOrdinaryWordAndCancelStoreNothing() {
        CompletableFuture<Boolean> cancelled = ask(ToolCaller.player(this.uuid));
        say("cancel");
        assertFalse(cancelled.join());
        CompletableFuture<Boolean> word = ask(ToolCaller.player(this.uuid));
        say("hello");
        assertThrows(CompletionException.class, word::join);
        assertFalse(hasKey());
    }

    @Test
    void theKeyOfTheServerCountsAtOnce() {
        CompletableFuture<Boolean> saved = ask(ToolCaller.SERVER);
        say(KEY);
        assertTrue(saved.join());
        assertEquals(KEY, this.provider.token());
        assertFalse(hasKey());
    }
}
