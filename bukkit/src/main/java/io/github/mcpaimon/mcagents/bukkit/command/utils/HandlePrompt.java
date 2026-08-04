package io.github.mcpaimon.mcagents.bukkit.command.utils;

import io.github.mcpaimon.mcagents.api.model.AIPrompt;
import io.github.mcpaimon.mcagents.bukkit.command.MCAgentsCommand;
import io.github.mcpaimon.mcagents.bukkit.util.AIErrors;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider.PromptEntry;
import io.github.mcpaimon.mcagents.tools.AITool;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Utility class to handle running reusable prompts. The console runs the server prompts
 * stored in {@code plugins/MCAgents/prompts.json} (that registry is console only), while
 * players run the personal prompts they have saved in the database.
 */
public class HandlePrompt {

    /**
     * Prevents instantiation: this class is a holder of a static subcommand handler.
     */
    private HandlePrompt() {
    }

    /** The console prompt id used when none is supplied on the command line. */
    private static final String DEFAULT_PROMPT_ID = "example";

    /**
     * Runs a reusable prompt. When the entry names tools, only those tools are sent to the
     * AI; otherwise the full category and tool selection workflow is used.
     *
     * @param command The main MCAgentsCommand instance.
     * @param sender  The sender of the command.
     * @param type    The account type.
     * @param uuid    The unique identifier of the account.
     * @param args    Command arguments; {@code args[1]}, when present, is the prompt id.
     */
    public static void invoke(MCAgentsCommand command, CommandSender sender, String type, String uuid, String[] args) {
        if (sender instanceof Player) {
            invokePlayerPrompt(command, sender, type, uuid, args);
        } else {
            invokeConsolePrompt(command, sender, type, uuid, args);
        }
    }

    /**
     * Runs a server prompt from the file backed registry. {@code prompts.json} is
     * available to the console only, so this path never serves players.
     */
    private static void invokeConsolePrompt(MCAgentsCommand command, CommandSender sender, String type, String uuid, String[] args) {
        String id = (args.length > 1) ? args[1] : DEFAULT_PROMPT_ID;
        PromptEntry entry = command.getProvider().getPrompt(id);

        if (entry == null) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Prompt '" + id + "' not found in prompts.json. Available: "
                    + ChatColor.GRAY + String.join(", ", command.getProvider().getPromptIds()));
            return;
        }

        runEntry(command, sender, type, uuid, id, entry.prompt(), entry.tools());
    }

    /**
     * Runs one of the player's personal prompts stored in the database. Without an id the
     * player's saved prompt ids are listed instead.
     */
    private static void invokePlayerPrompt(MCAgentsCommand command, CommandSender sender, String type, String uuid, String[] args) {
        if (args.length < 2) {
            command.getProvider().getAccountPrompts(type, uuid).thenAccept(prompts -> {
                if (prompts.isEmpty()) {
                    sender.sendMessage(ChatColor.RED + "[MCAgents] You have no saved prompts yet. Ask the AI to save one with the create_prompt tool.");
                } else {
                    List<String> ids = new ArrayList<>();
                    for (AIPrompt prompt : prompts) {
                        ids.add(prompt.promptId());
                    }
                    sender.sendMessage(ChatColor.YELLOW + "[MCAgents] Usage: /ai prompt <id>. Your prompts: "
                            + ChatColor.GRAY + String.join(", ", ids));
                }
            }).exceptionally(e -> {
                sender.sendMessage(ChatColor.RED + "[MCAgents] Error: " + AIErrors.rootMessage(e));
                return null;
            });
            return;
        }

        String id = args[1];
        command.getProvider().getAccountPrompt(type, uuid, id).thenAccept(promptOpt -> {
            if (promptOpt.isEmpty()) {
                sender.sendMessage(ChatColor.RED + "[MCAgents] You have no saved prompt named '" + id
                        + "'. Run /ai prompt to list your prompts.");
                return;
            }
            AIPrompt entry = promptOpt.get();
            runEntry(command, sender, type, uuid, id, entry.prompt(), MCAgentsProvider.parseToolList(entry.tools()));
        }).exceptionally(e -> {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Error: " + AIErrors.rootMessage(e));
            return null;
        });
    }

    /**
     * Shared execution path: validates the prompt text and dispatches it, restricted to
     * the named tools when any of them resolve to registered tools.
     */
    private static void runEntry(MCAgentsCommand command, CommandSender sender, String type, String uuid, String id, String promptText, List<String> toolNames) {
        if (promptText == null || promptText.isBlank()) {
            sender.sendMessage(ChatColor.RED + "[MCAgents] Prompt '" + id + "' has no text.");
            return;
        }

        List<AITool> tools = HandleAsk.resolveTools(command.getProvider(), toolNames);
        if (tools.isEmpty()) {
            // No specific tools requested: run the full category and tool selection workflow.
            HandleAsk.invoke(command, sender, type, uuid, promptText);
        } else {
            HandleAsk.invokeWithTools(command, sender, type, uuid, promptText, tools);
        }
    }
}
