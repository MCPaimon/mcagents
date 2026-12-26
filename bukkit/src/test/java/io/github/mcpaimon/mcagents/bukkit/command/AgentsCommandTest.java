package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcpaimon.mcagents.bukkit.Permissions;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.MCAgentsProviderFactory;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.common.prompt.PromptRegistry;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolConfirmations;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Timeout(20)
class AgentsCommandTest {

    @TempDir
    Path folder;

    private final CommandSender operator = mock(CommandSender.class);
    private MCAgentsProvider provider;
    private AgentsCommand command;

    @BeforeEach
    void open() {
        when(this.operator.hasPermission(anyString())).thenReturn(true);
        Logger logger = Logger.getLogger("test");
        this.provider = MCAgentsProviderFactory.create("sqlite", Map.of("file", this.folder.resolve("a.db").toString()),
                "a secret", new ProviderSettings(null, "", Map.of(), 1, 1),
                new ToolRegistry(logger, (caller, tool) -> true, tool -> { },
                        new ToolConfirmations((asked, code, lines) -> false)),
                new CategoryRegistry(logger, (id, description) -> { }),
                new PromptRegistry(logger, Optional::empty, prompt -> { }), logger);
        this.provider.addModel("a/one").join();
        this.command = new AgentsCommand(this.provider, new KeyQuestion(this.provider, (key, value) -> { }));
    }

    @AfterEach
    void close() {
        this.provider.close().join();
    }

    @Test
    void registersTheCompleterBesideTheExecutor() {
        PluginCommand agents = mock(PluginCommand.class);

        this.command.register(agents);

        verify(agents).setExecutor(this.command);
        verify(agents).setTabCompleter(this.command);
    }

    @Test
    void completesEverySubcommandAndItsArguments() throws InterruptedException {
        assertEquals(List.of("token", "model", "mode", "provider", "confirm", "deny"), complete(this.operator, ""));
        assertEquals(List.of("model", "mode"), complete(this.operator, "MO"));
        assertEquals(List.of("set"), complete(this.operator, "token", ""));
        assertEquals(List.of("set", "add"), complete(this.operator, "model", ""));
        assertEquals(List.of("agentic", "filter", "manual"), complete(this.operator, "mode", ""));
        assertEquals(List.of("list", "add"), complete(this.operator, "provider", ""));
        assertEquals(List.of("a/one"), completeOnceRead("model", "set", ""));
        assertEquals(List.of("openrouter"), completeOnceRead("token", "set", ""));
        assertEquals(List.of(), complete(this.operator, "mode", "manual", ""));
    }

    @Test
    void offersOnlyWhatTheSenderMayUse() {
        CommandSender player = mock(CommandSender.class);
        assertEquals(List.of(), complete(player, ""));

        when(player.hasPermission(Permissions.COMMAND)).thenReturn(true);
        when(player.hasPermission(Permissions.COMMAND_MODEL)).thenReturn(true);
        assertEquals(List.of("model"), complete(player, ""));
        assertEquals(List.of("set"), complete(player, "model", ""));
        assertEquals(List.of(), complete(player, "mode", ""));
    }

    /** What the database holds is read in the background, so it may come a moment later. */
    private List<String> completeOnceRead(String... args) throws InterruptedException {
        while (complete(this.operator, args).isEmpty()) {
            Thread.sleep(5);
        }
        return complete(this.operator, args);
    }

    private List<String> complete(CommandSender sender, String... args) {
        return this.command.onTabComplete(sender, null, "agents", args);
    }
}
