package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.MCAgentsProviderFactory;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.common.prompt.PromptRegistry;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolConfirmations;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import org.bukkit.entity.Player;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A key typed in the chat is stored and reaches nobody else. */
@Timeout(20)
class KeyQuestionTest {

    private static final String KEY = "sk-or-v1-0123456789abcdef";

    @TempDir
    Path folder;

    private final UUID uuid = UUID.randomUUID();
    private final BlockingQueue<String> messages = new LinkedBlockingQueue<>();
    private final Player player = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
            (self, method, arguments) -> {
                if (method.getName().equals("sendMessage")) {
                    this.messages.add(String.valueOf(arguments[0]));
                }
                return method.getName().equals("getUniqueId") ? this.uuid : null;
            });
    private MCAgentsProvider provider;
    private KeyQuestion question;

    @BeforeEach
    void open() {
        Logger logger = Logger.getLogger("test");
        this.provider = MCAgentsProviderFactory.create("sqlite", Map.of("file", this.folder.resolve("a.db").toString()),
                "a secret", new ProviderSettings(null, "", Map.of(), 1, 1),
                new ToolRegistry(logger, (caller, tool) -> true, tool -> { },
                        new ToolConfirmations((asked, code, lines) -> false)),
                new CategoryRegistry(logger, (id, description) -> { }),
                new PromptRegistry(logger, Optional::empty, prompt -> { }), logger);
        this.question = new KeyQuestion(this.provider);
    }

    @AfterEach
    void close() {
        this.provider.close().join();
    }

    private AsyncPlayerChatEvent say(String text) {
        AsyncPlayerChatEvent event = new AsyncPlayerChatEvent(true, this.player, text, Set.of());
        this.question.onChat(event);
        return event;
    }

    private boolean hasKey() {
        return this.provider.hasKey(ToolCaller.player(this.uuid)).join();
    }

    @Test
    void onlyTheMessageAfterTheQuestionIsTaken() throws InterruptedException {
        assertFalse(say(KEY).isCancelled());
        assertFalse(hasKey());

        this.question.ask(this.player);
        this.messages.take();
        AsyncPlayerChatEvent answer = say(KEY);
        assertTrue(answer.isCancelled());
        assertFalse(answer.getMessage().contains(KEY));
        assertTrue(this.messages.take().contains("has been saved"));
        assertTrue(hasKey());
        assertFalse(say("hello").isCancelled());
    }

    @Test
    void anOrdinaryWordAndCancelStoreNothing() {
        for (String text : new String[]{"cancel", "hello"}) {
            this.question.ask(this.player);
            assertTrue(say(text).isCancelled());
        }
        assertEquals(4, this.messages.size());
        assertFalse(hasKey());
    }
}
