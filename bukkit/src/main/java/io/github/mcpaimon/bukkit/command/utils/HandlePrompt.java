package io.github.mcpaimon.bukkit.command.utils;

import io.github.mcpaimon.bukkit.command.MCAgentsCommand;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

/**
 * Utility class to handle generating requests from the PROMPTS.md file.
 */
public class HandlePrompt {

    /**
     * Invokes the reading of the PROMPTS.md file and sends the content as a prompt.
     *
     * @param command The main MCAgentsCommand instance.
     * @param sender  The sender of the command.
     * @param type    The account type.
     * @param uuid    The unique identifier of the account.
     * @param args    Additional arguments to append to the file content.
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender, String type, String uuid, String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: You do not have permission to use this command.");
            return;
        }
        
        File promptsFile = new File(command.getPlugin().getDataFolder().getParentFile(), "MCAgents/PROMPTS.md");
        
        if (!promptsFile.exists()) {
            try {
                promptsFile.getParentFile().mkdirs();
                String defaultPrompt = "What is the weather like in Bangkok right now, and also in China? How about France? What time is it on the server right now?";
                Files.writeString(promptsFile.toPath(), defaultPrompt, StandardCharsets.UTF_8);
                sender.sendMessage(ChatColor.YELLOW + "[MCAgents] Created default PROMPTS.md file.");
            } catch (IOException e) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error creating PROMPTS.md: " + e.getMessage());
                return;
            }
        }
        
        try {
            String promptText = Files.readString(promptsFile.toPath(), StandardCharsets.UTF_8).trim();
            
            if (promptText.isEmpty()) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: plugins/MCAgents/PROMPTS.md is empty.");
                return;
            }
            
            if (args.length > 1) {
                String additionalPrompt = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                promptText = promptText + "\n" + additionalPrompt;
            }
            
            HandleAsk.invoke(command, sender, type, uuid, promptText);
        } catch (IOException e) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error reading PROMPTS.md: " + e.getMessage());
        }
    }
}
