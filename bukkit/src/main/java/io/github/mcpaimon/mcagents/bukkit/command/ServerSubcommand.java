package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** {@code /agents server <token|model> set}: the key and the model of the server, which its operators use too. */
final class ServerSubcommand {

    private final TokenSubcommand token;
    private final ModelSubcommand model;

    ServerSubcommand(TokenSubcommand token, ModelSubcommand model) {
        this.token = token;
        this.model = model;
    }

    void run(CommandSender sender, ToolCaller caller, String[] args) {
        String[] rest = Arrays.copyOfRange(args, 1, args.length);
        switch (rest.length == 0 ? "" : rest[0].toLowerCase(Locale.ROOT)) {
            case "token" -> this.token.run(sender, caller, ToolCaller.SERVER, rest);
            case "model" -> this.model.run(sender, ToolCaller.SERVER, rest);
            default -> sender.sendMessage(ChatColor.RED + "[MCAgents] Usage: /agents server <token set [provider]|model set <model>>");
        }
    }

    /** {@return what can follow {@code /agents server}} */
    static List<String> choices() {
        return List.of("token", "model");
    }
}
