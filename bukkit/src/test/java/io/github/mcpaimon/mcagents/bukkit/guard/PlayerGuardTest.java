package io.github.mcpaimon.mcagents.bukkit.guard;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** Only the console, operators and trusted players talk to the AI without the guard. */
class PlayerGuardTest {

    private final PlayerGuard guard = new PlayerGuard("rules");

    @Test
    void onlyTrustedCallersHaveNoGuard() {
        UUID uuid = UUID.randomUUID();
        Player player = mock(Player.class);
        try (MockedStatic<Bukkit> server = mockStatic(Bukkit.class)) {
            assertEquals("", this.guard.apply(ToolCaller.SERVER));
            assertEquals("rules", this.guard.apply(ToolCaller.player(uuid)), "a player who left");

            server.when(() -> Bukkit.getPlayer(uuid)).thenReturn(player);
            assertEquals("rules", this.guard.apply(ToolCaller.player(uuid)));

            when(player.hasPermission(Permissions.UNGUARDED)).thenReturn(true);
            assertEquals("", this.guard.apply(ToolCaller.player(uuid)));

            when(player.hasPermission(Permissions.UNGUARDED)).thenReturn(false);
            when(player.isOp()).thenReturn(true);
            assertEquals("", this.guard.apply(ToolCaller.player(uuid)));
            assertEquals("rules", this.guard.apply(new ToolCaller("party", uuid.toString())));
        }
    }
}
