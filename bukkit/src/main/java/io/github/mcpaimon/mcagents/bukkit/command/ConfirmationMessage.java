package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.tool.ConfirmationScreen;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

/** Shows a waiting tool call to the player or, for the server, on the console. */
public final class ConfirmationMessage implements ConfirmationScreen {

    @Override
    public boolean show(ToolCaller caller, String code, List<String> lines) {
        CommandSender person = caller.isServer() ? Bukkit.getConsoleSender()
                : caller.playerUuid().map(Bukkit::getPlayer).orElse(null);
        if (person == null) {
            return false;
        }
        person.sendMessage(ChatColor.GOLD + "[MCAgents] The AI wants to use a tool for you. Read it before you confirm:");
        lines.forEach(line -> person.sendMessage(ChatColor.WHITE + line));
        person.sendMessage(ChatColor.GOLD + "[MCAgents] To run it, type /agents confirm " + code
                + " within 2 minutes. If you did not ask for this, do nothing.");
        return true;
    }
}
