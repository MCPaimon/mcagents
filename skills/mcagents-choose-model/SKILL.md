---
name: mcagents-choose-model
description: Lets another plugin list the AI models registered in MCAgents, register a new one and choose the model that answers a player. Use it when your plugin has its own menu or command for the AI model.
metadata:
  tags: agents/skill plugin/mcagents
  updated: "2026-12-26"
---

# Choose a Model with MCAgents

Lists the models of the server and stores which one answers an account.

## When to Use

- A menu of your plugin lets a player pick the AI model that answers them.
- Your plugin needs a certain model to be there and registers it.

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
    compileOnly 'io.github.mcpaimon:mcagents-common:10.3.0'
}
```

- `compileOnly` matters: the server loads these classes from the plugins, so never put them into your jar.
- `plugin.yml`, with these exact names:

```yaml
depend: [MCLibs]
softdepend: [MCAgents]
```

## Steps

1. Add the class that talks to MCAgents:

```java
package com.example.models;

import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** The AI models of the server and the choice of each player. */
public final class AgentModels {

    /** Lists the models a player can choose. */
    public CompletableFuture<List<String>> all() {
        MCAgentsProvider provider = provider();
        return provider == null ? CompletableFuture.completedFuture(List.of()) : provider.models();
    }

    /** Chooses the model that answers a player. */
    public CompletableFuture<Void> choose(UUID player, String model) {
        MCAgentsProvider provider = provider();
        return provider == null ? notRunning() : provider.selectModel(ToolCaller.player(player), model);
    }

    /** Registers a model for the whole server. */
    public CompletableFuture<Void> add(String model) {
        MCAgentsProvider provider = provider();
        return provider == null ? notRunning() : provider.addModel(model);
    }

    private static CompletableFuture<Void> notRunning() {
        return CompletableFuture.failedFuture(new IllegalStateException("MCAgents is not running."));
    }

    private static MCAgentsProvider provider() {
        return Bukkit.getPluginManager().isPluginEnabled("MCAgents")
                ? Bukkit.getServicesManager().load(MCAgentsProvider.class) : null;
    }
}
```

2. Offer only what `all()` returned, and pass the chosen text on unchanged.

The provider exists only while MCAgents is enabled, so look it up on each use and do not keep it. The class `AgentModels` is the only one that names `MCAgentsProvider`. The check for the plugin comes first, so nothing fails on a server without MCAgents. Do not name `MCAgentsProvider` in your main class.

## What You Call

On `io.github.mcpaimon.mcagents.common.MCAgentsProvider`:

- `CompletableFuture<List<String>> models()`: the ids of the registered models, such as `openrouter/free`. One of another AI provider than OpenRouter is `{provider}:{model}`, such as `openai:gpt-5`.
- `CompletableFuture<Void> selectModel(ToolCaller caller, String model)`: stores the choice. The model must be written exactly as `models()` lists it. It fails when the model is not registered.
- `CompletableFuture<Void> addModel(String model)`: registers a model for every account: an OpenRouter id in lower case, or `{provider}:{model}`. One that is there already is left as it is. Nothing checks that the provider has the model.
- `CompletableFuture<Boolean> removeModel(String model)`, since 10.5.0: removes a model for every account; who chose it has the default again. It answers false for a model that is not there or that a saved conversation names.
- `CompletableFuture<List<AiPlatform>> providers()`: the AI providers. `AiPlatform(int id, String name, String url)` is in `io.github.mcpaimon.mcagents.api.database`.
- `CompletableFuture<Void> addProvider(String name, String url)`: adds one whose API speaks chat completions as OpenAI does, such as `https://api.openai.com/v1`. It fails when the name is taken or has other characters than `a-z`, `0-9` and `-`, or the address is not https.

`ToolCaller(String accountType, String accountUuid)` names the account. Use `ToolCaller.player(UUID playerUuid)` for something a player asked for and `ToolCaller.SERVER` for what the server does by itself. Another kind of owner, such as a town, is `new ToolCaller("town", townUuid.toString())`; the identifier must be a UUID.

## Rules

- Let a player choose only for themselves.
- `addModel` and `addProvider` change what every player can choose, and keys are sent to the address of a provider. Let only operators or the server do it.

## Failures and Threads

- The futures fail when the database cannot be reached or the identifier is not a UUID.
- The function returns at once and may be called on a game thread. The future completes on another thread, so go back through the scheduler before you touch a player, a world or an inventory. This also holds on Folia. Never call `join()` or `get()` on a game thread. The scheduler is `PlatformSchedulers.create(plugin)` in `io.github.mcengine.mclibs.bukkit.scheduler`: `runForEntity(player, task)`.

## Without the Plugin

`all()` is empty, and `choose` and `add` fail with `MCAgents is not running.`

## Verification

1. Without MCAgents, open the menu. It is empty and the log has no `NoClassDefFoundError`.
2. With MCAgents enabled, the list holds the models of its settings.
3. Choose one, then ask an agent as that player. The model that answers is the chosen one.
