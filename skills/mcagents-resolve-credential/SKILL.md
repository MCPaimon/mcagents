---
name: mcagents-resolve-credential
description: Lets another plugin find out which AI model a player runs on in MCAgents and whether a key pays for it, without ever seeing the key. Use it before you offer an AI feature or send a request for a player.
metadata:
  tags: agents/skill plugin/mcagents
  updated: "2026-12-24"
---

# Resolve a Credential with MCAgents

Tells which model answers a caller and whether they have an API key, so you can explain what is missing before anything is sent.

## When to Use

- A menu or command of your plugin needs an AI and must tell a player to store a key first.
- You need the name of the model a request for a player has to use.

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
    compileOnly 'io.github.mcengine:mclibs-bukkit:0.12.0'
}
```

- `compileOnly` matters: the server loads these classes from the plugins, so never put them into your jar.
- `plugin.yml`, with these exact names:

```yaml
depend: [MCLibs]
softdepend: [MCAgents]
```

## Steps

1. Add the class that checks:

```java
package com.example.check;

import io.github.mcengine.mclibs.api.agent.AgentCredential;
import io.github.mcengine.mclibs.api.agent.AgentService;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.bukkit.agent.AgentServices;
import org.bukkit.plugin.Plugin;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Tells a player what is missing before they can use the AI. */
public final class AiReadiness {

    private final Plugin plugin;

    public AiReadiness(Plugin plugin) {
        this.plugin = plugin;
    }

    /** Returns a future holding what is missing, empty when the player is ready. */
    public CompletableFuture<Optional<String>> missing(UUID player) {
        Optional<AgentService> agents = AgentServices.find(this.plugin);
        if (agents.isEmpty()) {
            return CompletableFuture.completedFuture(Optional.of("This server has no AI."));
        }
        return agents.get().resolveCredential(ToolCaller.player(player)).thenApply(AiReadiness::explain);
    }

    private static Optional<String> explain(Optional<AgentCredential> found) {
        if (found.isEmpty()) {
            return Optional.of("Choose a model first: /agents model set <model>");
        }
        return found.get().hasKey() ? Optional.empty()
                : Optional.of("Store your key first: /agents token set");
    }
}
```

2. Send a message to the player only after going back to their thread: `scheduler.runForEntity(player, () -> player.sendMessage(text))`, with the scheduler from `PlatformSchedulers.create(plugin)` in `io.github.mcengine.mclibs.bukkit.scheduler`.

## What You Get

- `CompletableFuture<Optional<AgentCredential>> resolveCredential(ToolCaller caller)` on `io.github.mcengine.mclibs.api.agent.AgentService`. Empty when the caller has no model, which happens only when they chose none and the server has no default.
- `AgentCredential(String model, boolean hasKey)`: the model the caller chose, or else the default of the server, and whether a key pays for it. The key itself is never handed out.
- `ToolCaller(String accountType, String accountUuid)` names the account. Use `ToolCaller.player(UUID playerUuid)` for something a player asked for and `ToolCaller.SERVER` for what the server does by itself. Another kind of owner, such as a town, is `new ToolCaller("town", townUuid.toString())`; the identifier must be a UUID.
- A player pays with their own key. An operator who is online gets the model and the key of the server, and their own only when the server has no key. So does `ToolCaller.SERVER`. An operator sets both with `/agents server`.

## Failures and Threads

- The future fails when the database cannot be reached or the identifier is not a UUID.
- `hasKey` tells that a key is stored, not that the AI service accepts it. A request can still fail.
- The function returns at once and may be called on a game thread. The future completes on another thread, so go back through the scheduler before you touch a player, a world or an inventory. This also holds on Folia. Never call `join()` or `get()` on a game thread.

## Without the Plugin

`AgentServices.find(plugin)` is empty while MCAgents is missing or not enabled, and the class says that the server has no AI. Look it up on each use.

## Verification

1. Without MCAgents, the text is `This server has no AI.`
2. With MCAgents and no key, it asks for a key.
3. After `/agents token set`, nothing is missing.
