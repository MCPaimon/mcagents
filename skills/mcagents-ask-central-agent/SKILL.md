---
name: mcagents-ask-central-agent
description: Lets another plugin ask the agent of the MCEngine central server, which searches the knowledge of the whole network and the web, through MCAgents. Use it when an answer needs facts from other servers of the network or a web search.
metadata:
  tags: agents/skill plugin/mcagents
  updated: "2026-12-24"
---

# Ask the Central Agent with MCAgents

Asks the agent that runs on the central server, not the one on this Minecraft server. Its answer names its sources.

## When to Use

- An answer needs facts from other servers of the network, or a web search.

Not for a normal prompt, and not for a question about this server: the central agent has none of its tools.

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
    compileOnly 'io.github.mcengine:plugin-libs-bukkit:0.7.0'
    compileOnly 'io.github.mcpaimon:mcagents-common:8.3.0'
}
```

- `compileOnly` matters: the server loads these classes from the plugins, so never put them into your jar.
- `plugin.yml`, with these exact names:

```yaml
depend: [MCLibs]
softdepend: [MCAgents]
```

- MCAgents runs with `database.type: central` in its `config.yml`. With every other storage there is no central agent.
- The caller has an API key in MCAgents, which pays for the answer.

## Steps

1. Add the class that asks:

```java
package com.example.facts;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.Bukkit;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Looks facts up with the agent of the central server. */
public final class FactFinder {

    public CompletableFuture<String> find(UUID player, String question) {
        MCAgentsProvider provider = provider();
        if (provider == null || !provider.hasGlobalAgent()) {
            return CompletableFuture.completedFuture("Error: This server cannot look facts up.");
        }
        return provider.askGlobalAgent(ToolCaller.player(player), question, false);
    }

    private static MCAgentsProvider provider() {
        return Bukkit.getPluginManager().isPluginEnabled("MCAgents")
                ? Bukkit.getServicesManager().load(MCAgentsProvider.class) : null;
    }
}
```

2. Ask one complete question. The agent does not know what was said before.

The provider exists only while MCAgents is enabled, so look it up on each use and do not keep it. The class `FactFinder` is the only one that names `MCAgentsProvider`. The check for the plugin comes first, so nothing fails on a server without MCAgents. Do not name `MCAgentsProvider` in your main class.

## What You Call

On `io.github.mcpaimon.mcagents.common.MCAgentsProvider`:

- `boolean hasGlobalAgent()`: true only with `database.type: central`. It answers from memory.
- `CompletableFuture<String> askGlobalAgent(ToolCaller caller, String question, boolean includeLogs)`: the answer, followed by a list that starts with `Sources:` when there are any. `includeLogs` lets the agent search the MCLog log of the whole network, which holds what every player wrote. Pass `true` only for someone who may read it, for example a player with the permission `mcvassago.mclog.search`.

`ToolCaller(String accountType, String accountUuid)` names the account. Use `ToolCaller.player(UUID playerUuid)` for something a player asked for and `ToolCaller.SERVER` for what the server does by itself. Another kind of owner, such as a town, is `new ToolCaller("town", townUuid.toString())`; the identifier must be a UUID.

## Failures and Threads

- A problem of the central server or a missing key arrives as a text that starts with `Error:`. Check for that before you show the text as an answer.
- The future fails with an `IllegalStateException` when `hasGlobalAgent()` is false, and when the identifier is not a UUID or the storage cannot be reached.
- The key of the caller is sent to the central server for this one question.
- The function returns at once and may be called on a game thread. The future completes on another thread, so go back through the scheduler before you touch a player, a world or an inventory. This also holds on Folia. Never call `join()` or `get()` on a game thread. The scheduler is `PlatformSchedulers.create(plugin)` in `io.github.mcengine.mclibs.bukkit.scheduler`: `runForEntity(player, task)`.

## Without the Plugin

The text says that the server cannot look facts up.

## Verification

1. Without MCAgents or with SQLite storage, you read `Error: This server cannot look facts up.`
2. With central storage and a key, ask something. The answer ends with its sources.
