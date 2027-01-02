package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.log.PluginLog;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.MCAgentsProviderFactory;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.common.prompt.PromptRegistry;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolConfirmations;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** What get_token returns is sent to an AI service, so it must never hold a key. */
class GetTokenToolTest {

    @TempDir
    Path folder;

    private final ToolCaller owner = ToolCaller.player(UUID.randomUUID());

    @BeforeAll
    static void serve() {
        PluginManager events = proxy(PluginManager.class, null);
        Bukkit.setServer(proxy(Server.class, events));
    }

    /** Answers with the plugin manager or a logger where asked for, and with nothing otherwise. */
    private static <T> T proxy(Class<T> type, PluginManager events) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (self, method, arguments) ->
                method.getReturnType() == Logger.class ? Logger.getLogger("test")
                        : method.getReturnType() == PluginManager.class ? events : null));
    }

    @Test
    void onlySaysWhetherAKeyIsSet() {
        Logger logger = Logger.getLogger("test");
        MCAgentsProvider provider = MCAgentsProviderFactory.create("sqlite",
                Map.of("file", this.folder.resolve("a.db").toString()), "a secret",
                new ProviderSettings(null, Map.of(), 1, 1),
                new ToolRegistry(logger, (caller, tool) -> true, tool -> { },
                        new ToolConfirmations((asked, code, lines) -> false)),
                new CategoryRegistry(logger, (id, description) -> { }),
                new PromptRegistry(logger, Optional::empty, prompt -> { }, id -> { }), caller -> "", caller -> false, logger, PluginLog.to(entry -> { }));
        provider.saveKey(this.owner, "", "sk-or-player").join();
        provider.saveKey(ToolCaller.SERVER, "", "sk-or-server").join();
        GetTokenTool tool = new GetTokenTool(provider);
        assertEquals("A token for openrouter is set on account type [player].",
                tool.execute(Map.of(), this.owner).join());
        assertEquals("A token for openrouter is set on account type [server].",
                tool.execute(Map.of(), ToolCaller.SERVER).join());
        assertEquals("Notice: No token for openrouter registered on account type [player].",
                tool.execute(Map.of(), ToolCaller.player(UUID.randomUUID())).join());
        provider.close().join();
    }
}
