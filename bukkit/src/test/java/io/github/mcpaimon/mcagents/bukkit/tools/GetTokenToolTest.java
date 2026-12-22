package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.account.ApiKeyResolver;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** What get_token returns is sent to an AI service, so it must never hold a key. */
class GetTokenToolTest {

    private final ToolCaller owner = ToolCaller.player(UUID.randomUUID());
    private final GetTokenTool tool = new GetTokenTool(new ApiKeyResolver("sk-or-server",
            caller -> CompletableFuture.completedFuture(caller.equals(this.owner) ? "sk-or-player" : "")));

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
        assertEquals("An OpenRouter token is set on account type [player].",
                this.tool.execute(Map.of(), this.owner).join());
        assertEquals("An OpenRouter token is set on account type [server].",
                this.tool.execute(Map.of(), ToolCaller.SERVER).join());
        assertEquals("Notice: No OpenRouter token registered on account type [player].",
                this.tool.execute(Map.of(), ToolCaller.player(UUID.randomUUID())).join());
    }
}
