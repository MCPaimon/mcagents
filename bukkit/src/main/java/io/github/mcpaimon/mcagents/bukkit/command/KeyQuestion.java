package io.github.mcpaimon.mcagents.bukkit.command;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Takes a player's API key from their next chat message. The server logs every
 * command, and a cancelled chat message reaches neither the log nor a player.
 */
public final class KeyQuestion implements Listener {

    /** Shorter than any key, so a word of an ordinary chat is not stored as one. */
    private static final int MIN_LENGTH = 16;

    private final MCAgentsProvider provider;
    private final Set<UUID> asked = ConcurrentHashMap.newKeySet();

    /**
     * Creates the question.
     *
     * @param provider Stores the keys.
     */
    public KeyQuestion(MCAgentsProvider provider) {
        this.provider = provider;
    }

    void ask(Player player) {
        this.asked.add(player.getUniqueId());
        player.sendMessage(ChatColor.YELLOW + "[MCAgents] Type your OpenRouter API key in the chat."
                + " Your next message is taken as the key and nobody else sees it. Type 'cancel' to stop.");
    }

    /**
     * Claims the answer before any other plugin reads the message.
     *
     * @param event The chat message.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        if (!this.asked.remove(event.getPlayer().getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        String key = event.getMessage().trim();
        event.setMessage("(hidden)");
        if (key.equalsIgnoreCase("cancel")) {
            player.sendMessage(ChatColor.YELLOW + "[MCAgents] No key was changed.");
            return;
        }
        if (key.length() < MIN_LENGTH) {
            player.sendMessage(ChatColor.RED + "[MCAgents] That is no API key, so nothing was saved. Type /agents token set to try again.");
            return;
        }
        this.provider.saveKey(ToolCaller.player(player.getUniqueId()), key).whenComplete((saved, error) ->
                player.sendMessage(error == null
                        ? ChatColor.GREEN + "[MCAgents] Your OpenRouter API key has been saved."
                        : ChatColor.RED + "[MCAgents] Error: Failed to save the key. " + ErrorText.of(error)));
    }

    /**
     * Forgets a player who left without an answer.
     *
     * @param event The event.
     */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.asked.remove(event.getPlayer().getUniqueId());
    }
}
