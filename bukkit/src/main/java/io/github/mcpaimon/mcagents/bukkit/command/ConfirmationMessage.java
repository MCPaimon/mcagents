package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.tool.ConfirmationScreen;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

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
        person.sendMessage(ChatColor.GOLD + "[MCAgents] Type /agents confirm " + code + " within 2 minutes to run it, or /agents deny "
                + code + " to refuse it. Refuse it if you did not ask for this.");
        if (person instanceof Player player) {
            player.spigot().sendMessage(button("[Run it]", ChatColor.GREEN, "/agents confirm " + code),
                    new TextComponent("  "), button("[Refuse]", ChatColor.RED, "/agents deny " + code));
        }
        return true;
    }

    private static TextComponent button(String text, ChatColor color, String command) {
        TextComponent button = new TextComponent(text);
        button.setColor(color.asBungee());
        button.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
        return button;
    }
}
