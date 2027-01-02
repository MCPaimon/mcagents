package io.github.mcpaimon.mcagents.bukkit.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import io.github.mcpaimon.mcagents.tools.ToolAccess;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;

/**
 * Read-only lookups of players that every conversation gets. A player the
 * caller cannot see counts as offline, and no place or address is ever told.
 */
final class PlayerTools {

    static final String CATEGORY_DESCRIPTION = "Looking up players: names, UUIDs and who is online.";

    /** More names than this are not worth their tokens. */
    private static final int MAX_LISTED = 200;

    private PlayerTools() {
    }

    static List<AgentTool> create(Executor gameThread) {
        return List.of(
                new Lookup("find_player", "Finds a player by name or UUID and tells their name, UUID and whether they are online.",
                        "{\"type\":\"object\",\"properties\":{\"player\":{\"type\":\"string\",\"description\":\"A name or a UUID\"}},"
                                + "\"required\":[\"player\"]}",
                        gameThread, (request) -> find(ToolArguments.text(request.arguments(), "player"), request.caller())),
                new Lookup("list_online_players", "Lists the players who are online, with their UUIDs.",
                        "{\"type\":\"object\",\"properties\":{}}", gameThread, (request) -> online(request.caller())));
    }

    private static String find(String wanted, ToolCaller caller) {
        if (wanted.isEmpty()) {
            return "Error: Give a name or a UUID.";
        }
        UUID id = uuidOf(wanted);
        Player online = id == null ? Bukkit.getPlayerExact(wanted) : Bukkit.getPlayer(id);
        if (online != null && sees(caller, online)) {
            return describe(online.getName(), online.getUniqueId(), true);
        }
        OfflinePlayer known = id == null ? cached(wanted) : Bukkit.getOfflinePlayer(id);
        return known == null || known.getName() == null || (id != null && online == null && !known.hasPlayedBefore())
                ? "Error: No player '" + wanted + "' is known to this server."
                : describe(known.getName(), known.getUniqueId(), false);
    }

    private static String online(ToolCaller caller) {
        List<Player> seen = Bukkit.getOnlinePlayers().stream().filter(player -> sees(caller, player))
                .map(player -> (Player) player).toList();
        StringBuilder text = new StringBuilder("Online: " + seen.size());
        seen.stream().limit(MAX_LISTED)
                .forEach(player -> text.append("\n").append(player.getName()).append(' ').append(player.getUniqueId()));
        return seen.size() > MAX_LISTED ? text.append("\n").append(seen.size() - MAX_LISTED).append(" more are not listed.").toString()
                : text.toString();
    }

    private static String describe(String name, UUID id, boolean online) {
        return "Name: " + name + "\nUUID: " + id + "\nOnline: " + (online ? "yes" : "no");
    }

    private static boolean sees(ToolCaller caller, Player player) {
        Player viewer = caller.playerUuid().map(Bukkit::getPlayer).orElse(null);
        return caller.isServer() || (viewer != null && viewer.canSee(player));
    }

    private static UUID uuidOf(String text) {
        try {
            return text.length() == 36 ? UUID.fromString(text) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Paper knows offline players by name without asking the web; Spigot has no such lookup. */
    private static OfflinePlayer cached(String name) {
        try {
            return (OfflinePlayer) Bukkit.getServer().getClass().getMethod("getOfflinePlayerIfCached", String.class)
                    .invoke(Bukkit.getServer(), name);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private record Request(Map<String, Object> arguments, ToolCaller caller) {
    }

    private record Lookup(String name, String description, String schema, Executor gameThread,
                          Function<Request, String> work) implements AgentTool {
        @Override public String getName() { return this.name; }
        @Override public String getDescription() { return this.description; }
        @Override public String getParametersJsonSchema() { return this.schema; }
        @Override public List<String> getCategories() { return List.of(ToolRegistry.GENERAL); }
        @Override public String getPermission() { return ToolAccess.defaultPermission(this.name); }

        @Override
        public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
            return CompletableFuture.supplyAsync(() -> this.work.apply(new Request(arguments, caller)), this.gameThread);
        }
    }
}
