---
name: mcagents-store-key
description: Lets another plugin store, replace or remove the AI API key of a player or another account in MCAgents, and check whether one is stored. Use it when your plugin has its own menu or command for the key, or owns accounts such as guilds or towns.
metadata:
  tags: agents/skill plugin/mcagents
  updated: "2026-12-26"
---

# Store an API Key with MCAgents

Stores the key an account pays its AI requests with. MCAgents encrypts it before it reaches the database.

## When to Use

- A menu or command of your plugin lets a player enter their API key.
- Your plugin owns accounts, such as towns, that pay for their own requests.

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
    maven {
        url = 'https://maven.pkg.github.com/MCPaimon/mcagents'
        credentials {
            username = System.getenv('GITHUB_ACTOR')
            password = System.getenv('GITHUB_TOKEN')
        }
    }
}

dependencies {
    compileOnly 'io.github.mcengine:mclibs-api:0.12.0'
    compileOnly 'io.github.mcengine:mclibs-bukkit:0.12.0'
    compileOnly 'io.github.mcpaimon:mcagents-common:10.1.0'
}
```

- `compileOnly` matters: the server loads these classes from the plugins, so never put them into your jar.
- `plugin.yml`, with these exact names:

```yaml
depend: [MCLibs]
softdepend: [MCAgents]
```

## Steps

1. Add the class that stores:

```java
package com.example.keys;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.Bukkit;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Keeps the AI keys of accounts in MCAgents. */
public final class AgentKeys {

    /** Stores a player's key for OpenRouter; blank removes it. */
    public CompletableFuture<Void> save(UUID player, String key) {
        MCAgentsProvider provider = provider();
        return provider == null
                ? CompletableFuture.failedFuture(new IllegalStateException("MCAgents is not running."))
                : provider.saveKey(ToolCaller.player(player), "", key);
    }

    /** Tells whether a player has a key. */
    public CompletableFuture<Boolean> has(UUID player) {
        MCAgentsProvider provider = provider();
        return provider == null ? CompletableFuture.completedFuture(false)
                : provider.hasKey(ToolCaller.player(player), "");
    }

    private static MCAgentsProvider provider() {
        return Bukkit.getPluginManager().isPluginEnabled("MCAgents")
                ? Bukkit.getServicesManager().load(MCAgentsProvider.class) : null;
    }
}
```

2. Show the result when the future completes. Tell the player when it failed; the key is not stored then.

The provider exists only while MCAgents is enabled, so look it up on each use and do not keep it. The class `AgentKeys` is the only one that names `MCAgentsProvider`. The check for the plugin comes first, so nothing fails on a server without MCAgents. Do not name `MCAgentsProvider` in your main class.

## What You Call

On `io.github.mcpaimon.mcagents.common.MCAgentsProvider`:

- `CompletableFuture<Void> saveKey(ToolCaller caller, String provider, String key)`: stores the key and replaces the earlier one. A blank key removes it.
- `CompletableFuture<Boolean> hasKey(ToolCaller caller, String provider)`: false when there is none. No function returns the key.
- `provider` is the name of the AI provider the key is for, such as `openai`. Blank means OpenRouter. Both fail when there is no such provider.

`ToolCaller(String accountType, String accountUuid)` names the account. Use `ToolCaller.player(UUID playerUuid)` for something a player asked for and `ToolCaller.SERVER` for what the server does by itself. Another kind of owner, such as a town, is `new ToolCaller("town", townUuid.toString())`; the identifier must be a UUID.

## Rules

- Let a player change only their own key. Check a permission before you change the key of anyone else.
- Never log the key, show it or keep it. Never take it from a command: the server writes every command to its log. Ask for it in a chat message that you cancel.
- A key stored for `ToolCaller.SERVER` is the key of the server. The console, every operator and every plugin without a key of its own spend it, on each server with the same database. Let only an operator set it.

## Failures and Threads

- `saveKey` fails when the key holds a space or an invisible character, when it could not be encrypted, and when the database cannot be reached or the identifier is not a UUID. `hasKey` fails for the last two.
- The function returns at once and may be called on a game thread. The future completes on another thread, so go back through the scheduler before you touch a player, a world or an inventory. This also holds on Folia. Never call `join()` or `get()` on a game thread. The scheduler is `PlatformSchedulers.create(plugin)` in `io.github.mcengine.mclibs.bukkit.scheduler`: `runForEntity(player, task)`.

## Without the Plugin

`save` fails with `MCAgents is not running.` and `has` is false. Hide the menu then.

## Verification

1. Without MCAgents, open the menu or run the command. The log has no `NoClassDefFoundError`.
2. Save a key, then `has` is true. Save a blank one, then it is false.
