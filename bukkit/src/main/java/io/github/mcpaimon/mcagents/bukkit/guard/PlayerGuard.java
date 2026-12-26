package io.github.mcpaimon.mcagents.bukkit.guard;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.bukkit.Permissions;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.function.Function;

/**
 * Gives every caller but the server, operators and trusted players the guard prompt, so nobody can
 * talk the AI into writing code or harming the server.
 */
public final class PlayerGuard implements Function<ToolCaller, String> {

    private final String prompt;

    /**
     * @param prompt The {@code guard.prompt} of the settings.
     */
    public PlayerGuard(String prompt) {
        this.prompt = prompt;
    }

    @Override
    public String apply(ToolCaller caller) {
        return isTrusted(caller) ? "" : this.prompt;
    }

    /** A player who left is not trusted: nobody can check who they are any more. */
    private static boolean isTrusted(ToolCaller caller) {
        if (caller.isServer()) {
            return true;
        }
        Player player = caller.playerUuid().map(Bukkit::getPlayer).orElse(null);
        return player != null && (player.isOp() || player.hasPermission(Permissions.UNGUARDED));
    }
}
