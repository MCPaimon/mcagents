package io.github.mcpaimon.mcagents.bukkit.guard;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.function.Predicate;

/** Tells whether a caller is an operator who is online, so nobody spends the key of the server who may not. */
public final class ServerOperators implements Predicate<ToolCaller> {

    @Override
    public boolean test(ToolCaller caller) {
        return caller.playerUuid().map(Bukkit::getPlayer).filter(Player::isOp).isPresent();
    }
}
