---
name: mcagents-add-tool
description: Lets another plugin give the AI agents of a Minecraft server a new tool through MCAgents, with a permission node that decides which players may use it. Use it when an agent has to read or do something in your plugin, on SpigotMC, PaperMC or Folia.
metadata:
  tags: agents/skill plugin/mcagents
  updated: "2026-12-24"
---

# Add an AI Tool with MCAgents

Gives every AI agent of the server one more tool that runs code of your plugin. MCAgents picks the tool when a request needs it.

## When to Use

- An AI agent must read data of your plugin, such as the level of a player.
- An AI agent must do something in your plugin when a player asks for it.

Not for sending a prompt to the AI.

## Prerequisites

- Java 25 and Gradle. The libraries are on GitHub Packages, which needs a login: set the environment variables `GITHUB_ACTOR` (a GitHub user) and `GITHUB_TOKEN` (a token with `read:packages`). Never write their values into a file.

```gradle
repositories {
    maven {
        url = 'https://maven.pkg.github.com/MCEngine/mclibs'
        credentials {
            username = System.getenv('GITHUB_ACTOR')
            password = System.getenv('GITHUB_TOKEN')
        }
    }
}

dependencies {
    compileOnly 'io.github.mcengine:mclibs-api:0.12.0'
    compileOnly 'io.github.mcengine:mclibs-common:0.12.0'
    compileOnly 'io.github.mcengine:mclibs-bukkit:0.12.0'
}
```

- `compileOnly` matters: the server loads these classes from the plugins, so never put them into your jar.
- `plugin.yml`, with these exact names:

```yaml
depend: [MCLibs]
softdepend: [MCAgents]
```

- You know who may use the tool: every player or only operators. If nobody told you, ask before you write it.

## Steps

1. Write the tool. One class does one thing.

```java
package com.example.levels;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Tells the AI the experience level of the player it works for. */
public final class GetLevelTool implements AgentTool {

    private final PlatformScheduler scheduler;

    public GetLevelTool(PlatformScheduler scheduler) {
        this.scheduler = scheduler;
    }

    @Override
    public String getName() {
        return "get_player_level";
    }

    @Override
    public String getDescription() {
        return "Tells the experience level of the player who asks. Use it for questions about their level.";
    }

    @Override
    public String getParametersJsonSchema() {
        return "{\"type\":\"object\",\"properties\":{}}";
    }

    @Override
    public List<String> getCategories() {
        return List.of("levels");
    }

    @Override
    public String getPermission() {
        return "levels.tool.get_player_level";
    }

    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
        Player player = caller.playerUuid().map(Bukkit::getPlayer).orElse(null);
        if (player == null) {
            return CompletableFuture.completedFuture("Error: This tool needs a player who is online.");
        }
        CompletableFuture<String> answer = new CompletableFuture<>();
        this.scheduler.runForEntity(player,
                () -> answer.complete(player.getName() + " is level " + player.getLevel() + "."),
                () -> answer.complete("Error: The player left."));
        return answer;
    }
}
```

2. Register its category and the tool when your plugin enables:

```java
package com.example.levels;

import io.github.mcengine.mclibs.bukkit.agent.AgentServices;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformSchedulers;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class LevelsPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        AgentServices.find(this).ifPresent(agents ->
                agents.registerCategory("levels", "Tools that read the experience level of players."));
        AgentServices.register(this, List.of(new GetLevelTool(PlatformSchedulers.create(this))));
    }
}
```

3. Declare the permission node in your `plugin.yml`: `default: true` for a tool every player may use, `default: op` for operators only.

```yaml
permissions:
  levels.tool.get_player_level:
    description: Let the AI tell you your level.
    default: true
```

## The Contract of a Tool

`AgentTool` is `io.github.mcengine.mclibs.api.agent.AgentTool`:

| Function | Returns |
|---|---|
| `String getName()` | The name the AI calls it by: snake_case, and no other tool has it. |
| `String getDescription()` | What it does and when to use it, written for the AI. |
| `String getParametersJsonSchema()` | The JSON schema of the arguments, an `object`. |
| `List<String> getCategories()` | Category ids. The AI picks categories first, so a tool whose categories are all unknown is not found. Existing ids: `account_management`, `system_management`, `admin`, `time`, `climate`. |
| `String getPermission()` | The node that gates it. |
| `boolean needsConfirmation()` | False unless you override it. Return true for a tool that installs, deletes or changes something that matters. |
| `CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller)` | The text sent back to the AI. |

`ToolCaller(String accountType, String accountUuid)` names the account. Use `ToolCaller.player(UUID playerUuid)` for something a player asked for and `ToolCaller.SERVER` for what the server does by itself. Another kind of owner, such as a town, is `new ToolCaller("town", townUuid.toString())`; the identifier must be a UUID.

Read arguments with `io.github.mcengine.mclibs.common.agent.ToolArguments`, which never throws, because an AI leaves arguments out or sends numbers as text:

- `static String text(Map<String, Object> arguments, String name)`: trimmed, empty when it is missing.
- `static int integer(Map<String, Object> arguments, String name, int fallback, int min, int max)`: held between `min` and `max`.

The functions that register, on `io.github.mcengine.mclibs.api.agent.AgentService`:

- `void registerTool(AgentTool tool)`: a tool with the same name is replaced.
- `void registerCategory(String id, String description)`: saved in the settings of MCAgents. An existing id keeps its description.
- `Optional<AgentTool> tool(String name)`: finds a registered tool.
- `List<AgentTool> tools(String category)`: the tools of one category, such as `AgentTool.REWARD_CATEGORY`. `execute` on one asks nobody to confirm it.
- The category `general` is added to every request that names its tools. Keep it for read-only tools.

`static boolean AgentServices.register(Plugin plugin, List<? extends AgentTool> tools)` registers them all and logs the result.

## Rules

- MCAgents offers a tool to a player only when they are an operator or hold the node, and checks it again when the tool runs. The server may use every tool. A caller who is not online may use a tool only when its node has `default: true`.
- A node of your own that nobody declared is for operators only. Always declare it.
- The AI reads text that players wrote, and may do what it says. A tool whose `needsConfirmation()` is true counts as dangerous. In the mode `filter`, which players have unless they chose another with `/agents mode`, MCAgents shows the player, or the console for the server, the tool and all its arguments, and runs it only after `/agents confirm <code>`. In `manual` that counts for every tool, in `agentic` for none, so check what must never happen inside the tool. The AI waits for the answer for 2 minutes at most.
- The node lets a player use the tool for themselves. When an argument names another player, check in `execute` that the caller may do that, and refuse when in doubt.
- `execute` may run on any thread. Touch players and worlds only through the scheduler.
- Report a problem as a text that starts with `Error:`. A tool that throws or fails does not stop the agent; it is told that the tool failed.
- The answer is sent to an AI service. Never return a key, a password or an address.

## Without the Plugin

`AgentServices.register` logs one line and returns `false`, and your plugin runs on without the tool.

## Verification

1. Start the server without MCAgents. The log says `MCAgents is not running; no AI tools were registered.` and there is no error.
2. Add MCAgents. The log says `Registered 1 AI tools with MCAgents: get_player_level`.
3. Ask an agent for your level, for example with the plugin MCAgentsChat. The answer names it. Deny the node and ask again: the agent can no longer tell.
