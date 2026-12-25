---
name: mcagents-guard-key-tools
description: Lets another plugin watch or stop the AI when it is about to read, store, change or delete an API key or register a model in MCAgents, through cancellable Bukkit events. Use it for your own rules, an audit log or protected accounts.
metadata:
  tags: agents/skill plugin/mcagents
  updated: "2026-12-24"
---

# Guard the Key Tools of MCAgents

MCAgents fires an event before one of its own AI tools touches a key or adds a model. The person has already confirmed the call then, except for `get_token`. Your listener can cancel it and tell them why.

## When to Use

- An AI must not change the keys of certain accounts, such as those of guilds.
- You want to record what the AI did for whom.

The events are not fired for the `/agents` command or for calls from another plugin, only for the AI tools.

## Prerequisites

- Java 25 and Gradle. The libraries are on GitHub Packages, which needs a login: set the environment variables `GITHUB_ACTOR` (a GitHub user) and `GITHUB_TOKEN` (a token with `read:packages`). Never write their values into a file.

```gradle
repositories {
    maven {
        url = 'https://maven.pkg.github.com/MCEngine/plugin-libs'
        credentials {
            username = System.getenv('GITHUB_ACTOR')
            password = System.getenv('GITHUB_TOKEN')
        }
    }
    maven {
        url = 'https://maven.pkg.github.com/MCPaimon/mcagents'
        credentials {
            username = System.getenv('GITHUB_ACTOR')
            password = System.getenv('GITHUB_TOKEN')
        }
    }
}

dependencies {
    compileOnly 'io.github.mcengine:plugin-libs-api:0.7.0'
    compileOnly 'io.github.mcpaimon:mcagents-bukkit:8.3.0'
}
```

- `compileOnly` matters: the server loads these classes from the plugins, so never put them into your jar.
- `plugin.yml`, with these exact names:

```yaml
depend: [MCLibs]
softdepend: [MCAgents]
```

## Steps

1. Add the listener:

```java
package com.example.guard;

import io.github.mcpaimon.mcagents.bukkit.event.AgentActionEvent;
import io.github.mcpaimon.mcagents.bukkit.event.ChangeTokenEvent;
import io.github.mcpaimon.mcagents.bukkit.event.CreateModelEvent;
import io.github.mcpaimon.mcagents.bukkit.event.DeleteTokenEvent;
import io.github.mcpaimon.mcagents.bukkit.event.TokenActionEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/** Keeps the keys of guilds and the list of models out of the reach of the AI. */
public final class KeyGuard implements Listener {

    @EventHandler(ignoreCancelled = true)
    public void onChange(ChangeTokenEvent event) {
        protectGuild(event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDelete(DeleteTokenEvent event) {
        protectGuild(event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onModel(CreateModelEvent event) {
        if (!event.getCaller().isServer()) {
            refuse(event, "Only the server may register a model.");
        }
    }

    private static void protectGuild(TokenActionEvent event) {
        if ("guild".equalsIgnoreCase(event.getTarget().accountType())) {
            refuse(event, "Guild keys are changed in the guild menu.");
        }
    }

    private static void refuse(AgentActionEvent event, String reason) {
        event.setCancelled(true);
        event.setCancelReason(reason);
    }
}
```

2. Register it in `onEnable`, only when MCAgents is there:

```java
package com.example.guard;

import org.bukkit.plugin.java.JavaPlugin;

public final class GuardPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        if (getServer().getPluginManager().isPluginEnabled("MCAgents")) {
            getServer().getPluginManager().registerEvents(new KeyGuard(), this);
        }
    }
}
```

## The Events

They are in `io.github.mcpaimon.mcagents.bukkit.event`. Listen to the five concrete classes: Bukkit cannot listen to the abstract ones.

| Event | Fired before the AI | Own function |
|---|---|---|
| `SetTokenEvent` | Stores a key | `String getToken()` |
| `ChangeTokenEvent` | Replaces a key | `String getNewToken()` |
| `GetTokenEvent` | Checks whether a key is stored | None |
| `DeleteTokenEvent` | Removes a key | None |
| `CreateModelEvent` | Registers a model | `String getModelId()` |

- Every event extends `AgentActionEvent`: `ToolCaller getCaller()` is who the AI works for, `setCancelled(boolean cancel)` stops it, and `setCancelReason(String cancelReason)` is what the AI is told.
- The four about keys extend `TokenActionEvent`: `ToolCaller getTarget()` is the account the key belongs to.
- `ToolCaller(String accountType, String accountUuid)` is in `io.github.mcengine.mclibs.api.agent`. `isPlayer()` and `isServer()` tell the kind, and `Optional<UUID> playerUuid()` is the player.

## Rules

- `getToken()` and `getNewToken()` are the key in plain text. Never log, store or send them.
- The events are asynchronous. Do not touch players or worlds in the listener. Go through a scheduler, on Folia the one of the entity.
- MCAgents checks its own permissions first, so an event that arrives was already allowed.

## Without the Plugin

The listener is not registered, and your plugin runs without it. Do not name the event classes in your main class.

## Verification

1. Without MCAgents your plugin enables, and the log has no `NoClassDefFoundError`.
2. With it, ask an agent as a player who is an operator to register a model. The agent answers with your reason, and the model is not in the list of `/agents model set`.
