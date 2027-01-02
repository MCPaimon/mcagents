package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.log.PluginLog;
import io.github.mcpaimon.mcagents.bukkit.FakeModel;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.MCAgentsProviderFactory;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.common.prompt.PromptRegistry;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolConfirmations;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelSubcommandTest {

    @TempDir
    Path folder;

    @Test
    @Timeout(20)
    void aPlayerChoosesAModelNobodyAdded() throws Exception {
        FakeModel service = new FakeModel();
        Logger logger = Logger.getLogger("test");
        MCAgentsProvider provider = MCAgentsProviderFactory.create("sqlite", Map.of("file", this.folder.resolve("a.db").toString()),
                "a secret", new ProviderSettings(service.url(), Map.of(), 1, 1),
                new ToolRegistry(logger, (caller, tool) -> true, tool -> { },
                        new ToolConfirmations((asked, code, lines) -> false)),
                new CategoryRegistry(logger, (id, description) -> { }),
                new PromptRegistry(logger, Optional::empty, prompt -> { }, id -> { }), caller -> "", caller -> false, logger, PluginLog.to(entry -> { }));
        try {
            ModelSubcommand command = new ModelSubcommand(provider);
            BlockingQueue<String> messages = new LinkedBlockingQueue<>();
            CommandSender sender = (CommandSender) Proxy.newProxyInstance(CommandSender.class.getClassLoader(),
                    new Class<?>[]{CommandSender.class}, (self, method, arguments) -> {
                        if (method.getName().equals("isOp")) {
                            return false;
                        }
                        messages.add(String.valueOf(arguments[0]));
                        return null;
                    });
            ToolCaller player = ToolCaller.player(UUID.randomUUID());

            command.run(sender, player, new String[]{"model", "set", "a/one"});
            messages.take();
            String refusal = messages.take();
            assertTrue(refusal.contains("/agents token set openrouter"), refusal);

            provider.saveKey(player, "", "sk-or-player").join();
            command.run(sender, player, new String[]{"model", "set", "a/one"});
            messages.take();
            String answer = messages.take();
            assertTrue(answer.contains("successfully set to: a/one"), answer);
            assertEquals("a/one", provider.resolveCredential(player).join().orElseThrow().model());
        } finally {
            provider.close().join();
            service.close();
        }
    }
}
