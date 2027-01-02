package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.Modality;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.log.PluginLog;
import io.github.mcpaimon.mcagents.api.database.AgentLimit;
import io.github.mcpaimon.mcagents.bukkit.FakeModel;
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
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Timeout(20)
class AgentsCommandTest {

    @TempDir
    Path folder;

    private final CommandSender operator = mock(CommandSender.class);
    private FakeModel service;
    private MCAgentsProvider provider;
    private AgentsCommand command;

    @BeforeEach
    void open() throws java.io.IOException {
        this.service = new FakeModel();
        when(this.operator.hasPermission(anyString())).thenReturn(true);
        Logger logger = Logger.getLogger("test");
        this.provider = MCAgentsProviderFactory.create("sqlite", Map.of("file", this.folder.resolve("a.db").toString()),
                "a secret", new ProviderSettings(this.service.url(), Map.of(), 1, 1),
                new ToolRegistry(logger, (caller, tool) -> true, tool -> { },
                        new ToolConfirmations((asked, code, lines) -> false)),
                new CategoryRegistry(logger, (id, description) -> { }),
                new PromptRegistry(logger, Optional::empty, prompt -> { }, id -> { }), caller -> "", caller -> false, logger, PluginLog.to(entry -> { }));
        this.provider.addModel("a/one").join();
        this.command = new AgentsCommand(this.provider, new KeyQuestion(this.provider));
    }

    @AfterEach
    void close() {
        this.provider.close().join();
        this.service.close();
    }

    @Test
    void registersTheCompleterBesideTheExecutor() {
        PluginCommand agents = mock(PluginCommand.class);

        this.command.register(agents);

        verify(agents).setExecutor(this.command);
        verify(agents).setTabCompleter(this.command);
    }

    @Test
    void namesAddOnlyToSomeoneWhoMayUseIt() {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.hasPermission("mcpaimon.mcagents.command")).thenReturn(true);
        when(player.hasPermission("mcpaimon.mcagents.command.model")).thenReturn(true);
        when(player.hasPermission("mcpaimon.mcagents.command.provider")).thenReturn(true);

        this.command.onCommand(player, null, "agents", new String[] {"model"});
        this.command.onCommand(player, null, "agents", new String[] {"provider"});

        verify(player).sendMessage(contains("Usage: /agents model set <model>"));
        verify(player).sendMessage(contains("Usage: /agents provider list"));
        verify(player, never()).sendMessage(contains("add"));
    }

    @Test
    void completesEverySubcommandAndItsArguments() throws InterruptedException {
        assertEquals(List.of("token", "model", "server", "mode", "slave", "set", "iterations", "provider", "confirm", "deny"), complete(this.operator, ""));
        assertEquals(List.of("model", "mode"), complete(this.operator, "MO"));
        assertEquals(List.of("set"), complete(this.operator, "token", ""));
        assertEquals(List.of("set"), complete(this.operator, "model", ""));
        assertEquals(List.of("agentic", "filter", "manual"), complete(this.operator, "mode", ""));
        assertEquals(List.of("set"), complete(this.operator, "slave", ""));
        assertEquals(List.of("unlimit"), complete(this.operator, "slave", "set", "u"));
        assertEquals(List.of("1", "10"), complete(this.operator, "iterations", "set", "1"));
        assertEquals(List.of("unlimit"), complete(this.operator, "set", ""));
        assertEquals(List.of("list", "add"), complete(this.operator, "provider", ""));
        assertEquals(List.of("a/one"), completeOnceRead("model", "set", ""));
        assertEquals(List.of("openrouter"), completeOnceRead("token", "set", ""));
        assertEquals(List.of("token", "model"), complete(this.operator, "server", ""));
        assertEquals(List.of("set"), complete(this.operator, "server", "model", ""));
        assertEquals(List.of("a/one"), completeOnceRead("server", "model", "set", ""));
        assertEquals(List.of("openrouter"), completeOnceRead("server", "token", "set", ""));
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

    @Test
    void anOperatorChoosesTheModelOfTheServer() {
        this.command.onCommand(this.operator, null, "agents", new String[] {"server", "model", "set", "a/one"});
        verify(this.operator, timeout(5000)).sendMessage(contains("/agents server token set"));
        this.provider.saveKey(ToolCaller.SERVER, "", "sk-or-server").join();
        this.command.onCommand(this.operator, null, "agents", new String[] {"server", "model", "set", "a/one"});
        verify(this.operator, timeout(5000)).sendMessage(contains("The server and its operators use it now"));
        assertEquals("a/one", this.provider.model(Modality.TEXT));

        this.command.onCommand(this.operator, null, "agents", new String[] {"server", "token", "set", "sk-or-v1-0123456789abcdef0123456789"});
        verify(this.operator).sendMessage(contains("The key was not saved"));

        CommandSender player = mock(CommandSender.class);
        when(player.hasPermission(Permissions.COMMAND)).thenReturn(true);
        this.command.onCommand(player, null, "agents", new String[] {"server", "model", "set", "a/one"});
        verify(player, never()).sendMessage(contains("now"));
    }

    @Test
    void aPlayerChoosesHowManySlavesAndIsWarnedAboutNoLimit() {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.hasPermission(anyString())).thenReturn(true);
        ToolCaller caller = ToolCaller.player(player.getUniqueId());

        this.command.onCommand(player, null, "agents", new String[] {"slave", "set", "3"});
        verify(player, timeout(5000)).sendMessage(contains("up to 3 slaves"));
        assertEquals(3, this.provider.limits(caller).join().get(AgentLimit.SLAVES));

        this.command.onCommand(player, null, "agents", new String[] {"slave", "set", "11"});
        verify(player).sendMessage(contains("Usage: /agents slave set <0-10|unlimit>"));

        this.command.onCommand(player, null, "agents", new String[] {"set", "unlimit"});
        verify(player, timeout(5000)).sendMessage(contains("can use up all your tokens"));
        assertEquals(AgentLimit.UNLIMITED, this.provider.limits(caller).join().get(AgentLimit.SLAVES));

        this.command.onCommand(player, null, "agents", new String[] {"iterations", "set", "8"});
        verify(player, timeout(5000)).sendMessage(contains("up to 8 rounds"));

        this.command.onCommand(this.operator, null, "agents", new String[] {"slave", "set", "3"});
        verify(this.operator).sendMessage(contains("Only a player has this limit"));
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
