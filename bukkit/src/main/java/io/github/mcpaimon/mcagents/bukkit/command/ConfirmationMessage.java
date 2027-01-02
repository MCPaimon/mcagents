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
        String confirm = "/agents confirm " + code;
        String deny = "/agents deny " + code;
        if (person instanceof Player player) {
            player.spigot().sendMessage(text("[MCAgents] Type "), typed(confirm), text(" within 2 minutes to run it, or "),
                    typed(deny), text(" to refuse it. Refuse it if you did not ask for this."));
            player.spigot().sendMessage(button("[Run]", ChatColor.GREEN, confirm),
                    new TextComponent("  "), button("[Refuse]", ChatColor.RED, deny));
        } else {
            person.sendMessage(ChatColor.GOLD + "[MCAgents] Type " + confirm + " within 2 minutes to run it, or " + deny
                    + " to refuse it. Refuse it if you did not ask for this.");
        }
        return true;
    }

    private static TextComponent text(String text) {
        TextComponent component = new TextComponent(text);
        component.setColor(ChatColor.GOLD.asBungee());
        return component;
    }

    /** A command in the text; a click puts it in the chat line, and the player sends it. */
    private static TextComponent typed(String command) {
        TextComponent typed = new TextComponent(command);
        typed.setColor(ChatColor.YELLOW.asBungee());
        typed.setUnderlined(true);
        typed.setClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command));
        return typed;
    }

    private static TextComponent button(String text, ChatColor color, String command) {
        TextComponent button = new TextComponent(text);
        button.setColor(color.asBungee());
        button.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
        return button;
    }
}
